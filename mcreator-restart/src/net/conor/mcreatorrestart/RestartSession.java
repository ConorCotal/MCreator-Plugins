package net.conor.mcreatorrestart;

import net.mcreator.ui.MCreator;
import net.mcreator.ui.MCreatorTabs;
import net.mcreator.ui.component.JModElementProgressPanel;
import net.mcreator.ui.modgui.ModElementGUI;
import net.mcreator.ui.modgui.ModElementGUIPage;
import net.mcreator.ui.workspace.AbstractMainWorkspacePanel;
import net.mcreator.ui.workspace.AbstractWorkspacePanel;
import net.mcreator.ui.workspace.WorkspacePanel;
import net.mcreator.workspace.elements.ModElement;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.awt.Component;
import java.awt.Container;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

final class RestartSession {
	private static final Logger LOG = LogManager.getLogger("MCreatorRestart");
	private static final long MAX_STATE_AGE_MILLIS = 10 * 60 * 1000;
	private static final int MAX_TABS = 100;
	private static final String STATE_FILE_NAME = "mcreator-restart-session.properties";
	private static final String WORKSPACE_PANEL_FIELD = "currentTabPanel";

	private RestartSession() {
	}

	static Path save(MCreator mcreator, Path workspaceFile) throws IOException {
		Properties state = new Properties();
		state.setProperty("schemaVersion", "2");
		state.setProperty("workspace", workspaceFile.toAbsolutePath().normalize().toString());
		state.setProperty("createdAt", Long.toString(System.currentTimeMillis()));

		MCreatorTabs tabs = mcreator.getTabs();
		MCreatorTabs.Tab currentTab = tabs.getCurrentTab();
		String activeTab = "workspace";
		String activeElement = "";
		if (currentTab != null && currentTab.getContent() instanceof ModElementGUI<?> editor) {
			activeTab = "element";
			activeElement = editor.getModElement().getName();
		}
		state.setProperty("activeTab", activeTab);
		state.setProperty("activeElement", activeElement);
		state.setProperty("workspaceSection", getCurrentWorkspaceSection(mcreator));

		List<EditorTabState> openTabs = new ArrayList<>();
		for (MCreatorTabs.Tab tab : tabs.getTabs()) {
			if (tab.getContent() instanceof ModElementGUI<?> editor) {
				openTabs.add(new EditorTabState(editor.getModElement().getName(), getSelectedPage(editor)));
			} else if (tab != mcreator.workspaceTab) {
				LOG.warn("Tab {} is not a mod element editor and will not be restored", tab.getText());
			}
		}

		if (openTabs.size() > MAX_TABS)
			throw new IOException("Too many open editor tabs to save safely.");

		state.setProperty("tabCount", Integer.toString(openTabs.size()));
		for (int i = 0; i < openTabs.size(); i++) {
			EditorTabState tab = openTabs.get(i);
			state.setProperty("tab." + i + ".element", tab.elementName());
			state.setProperty("tab." + i + ".pageId", tab.pageId());
		}

		Path stateFile = Path.of(System.getProperty("user.home"), ".mcreator", STATE_FILE_NAME);
		Files.createDirectories(stateFile.getParent());
		Path temporaryFile = stateFile.resolveSibling(STATE_FILE_NAME + ".tmp");
		try {
			try (Writer writer = Files.newBufferedWriter(temporaryFile, StandardCharsets.UTF_8)) {
				state.store(writer, "MCreator restart session");
			}
			try {
				Files.move(temporaryFile, stateFile, StandardCopyOption.ATOMIC_MOVE,
						StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException exception) {
				Files.move(temporaryFile, stateFile, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temporaryFile);
		}

		return stateFile;
	}

	static void restore(MCreator mcreator) {
		Path stateFile = Path.of(System.getProperty("user.home"), ".mcreator", STATE_FILE_NAME);
		if (!Files.isRegularFile(stateFile))
			return;

		Properties state = new Properties();
		try (Reader reader = Files.newBufferedReader(stateFile, StandardCharsets.UTF_8)) {
			state.load(reader);
		} catch (IOException | IllegalArgumentException exception) {
			LOG.error("Could not read the saved MCreator tab state", exception);
			discard(stateFile);
			return;
		}

		discard(stateFile);
		if (!isStateForWorkspace(state, mcreator) || !isStateRecent(state)) {
			LOG.info("Ignoring an expired or mismatched MCreator tab state");
			return;
		}
		String schemaVersion = state.getProperty("schemaVersion", "1");
		if (!"1".equals(schemaVersion) && !"2".equals(schemaVersion)) {
			LOG.info("Ignoring an unsupported MCreator tab state version");
			return;
		}

		List<EditorTabState> openTabs;
		try {
			openTabs = readOpenTabs(state, schemaVersion);
		} catch (IllegalArgumentException exception) {
			LOG.error("The saved MCreator tab state is invalid", exception);
			return;
		}

		restoreWorkspaceSection(mcreator, state.getProperty("workspaceSection", ""));
		for (EditorTabState tab : openTabs) {
			try {
				restoreEditorTab(mcreator, tab);
			} catch (RuntimeException exception) {
				LOG.error("Could not restore editor tab for mod element {}", tab.elementName(), exception);
			}
		}

		String activeTab = state.getProperty("activeTab", "workspace");
		if ("element".equals(activeTab)) {
			showTabByElementName(mcreator, state.getProperty("activeElement", ""));
		} else {
			mcreator.getTabs().showTab(mcreator.workspaceTab);
		}
	}

	static void discard(Path stateFile) {
		try {
			Files.deleteIfExists(stateFile);
		} catch (IOException exception) {
			LOG.error("Could not remove the saved MCreator tab state", exception);
		}
	}

	private static boolean isStateForWorkspace(Properties state, MCreator mcreator) {
		String savedWorkspace = state.getProperty("workspace", "");
		String currentWorkspace = mcreator.getWorkspace().getFileManager().getWorkspaceFile().toPath()
				.toAbsolutePath().normalize().toString();
		return savedWorkspace.equalsIgnoreCase(currentWorkspace);
	}

	private static boolean isStateRecent(Properties state) {
		try {
			long createdAt = Long.parseLong(state.getProperty("createdAt", ""));
			long age = System.currentTimeMillis() - createdAt;
			return age >= 0 && age <= MAX_STATE_AGE_MILLIS;
		} catch (NumberFormatException exception) {
			return false;
		}
	}

	private static List<EditorTabState> readOpenTabs(Properties state, String schemaVersion) {
		int tabCount = Integer.parseInt(state.getProperty("tabCount", "0"));
		if (tabCount < 0 || tabCount > MAX_TABS)
			throw new IllegalArgumentException("Invalid open tab count: " + tabCount);

		List<EditorTabState> openTabs = new ArrayList<>(tabCount);
		for (int i = 0; i < tabCount; i++) {
			String elementName = state.getProperty("tab." + i + ".element");
			String pageId;
			if ("2".equals(schemaVersion)) {
				pageId = state.getProperty("tab." + i + ".pageId", "");
			} else {
				int legacyPageIndex = Integer.parseInt(state.getProperty("tab." + i + ".page", "-1"));
				if (legacyPageIndex < -1)
					throw new IllegalArgumentException("Invalid saved editor page at index " + i);
				pageId = "";
			}
			if (elementName == null || elementName.isBlank())
				throw new IllegalArgumentException("Invalid saved editor tab at index " + i);
			openTabs.add(new EditorTabState(elementName, pageId));
		}
		return openTabs;
	}

	private static void restoreEditorTab(MCreator mcreator, EditorTabState tab) {
		ModElement element = mcreator.getWorkspace().getModElementByName(tab.elementName());
		if (element == null || element.getGeneratableElement() == null) {
			LOG.warn("Could not restore editor tab for missing mod element {}", tab.elementName());
			return;
		}

		if (element.isCodeLocked()) {
			if (mcreator.getWorkspacePanel() instanceof WorkspacePanel workspacePanel) {
				workspacePanel.editCurrentlySelectedModElement(element, workspacePanel, 0, 0);
			} else {
				LOG.warn("Could not restore code editor tab for mod element {}", tab.elementName());
			}
			return;
		}

		ModElementGUI<?> editor = element.getType().getModElementGUI(mcreator, element, true);
		if (editor == null) {
			LOG.warn("Could not create editor for mod element {}", tab.elementName());
			return;
		}

		editor.showView();
		if (!tab.pageId().isBlank()) {
			for (ModElementGUIPage page : getPages(editor)) {
				if (page.getID().equals(tab.pageId())) {
					page.showThisPage();
					return;
				}
			}
			LOG.warn("Could not find editor page {} for mod element {}", tab.pageId(), tab.elementName());
		}
	}

	private static void showTabByElementName(MCreator mcreator, String elementName) {
		for (MCreatorTabs.Tab tab : mcreator.getTabs().getTabs()) {
			if (tab.getContent() instanceof ModElementGUI<?> editor
					&& editor.getModElement().getName().equals(elementName)) {
				mcreator.getTabs().showTab(tab);
				return;
			}
		}
		mcreator.getTabs().showTab(mcreator.workspaceTab);
	}

	private static String getSelectedPage(ModElementGUI<?> editor) {
		List<ModElementGUIPage> pages = getPages(editor);
		JModElementProgressPanel pagePanel = findPagePanel(editor, pages);
		if (pagePanel == null)
			return "";

		int pageIndex = pagePanel.getPage();
		if (pageIndex >= 0 && pageIndex < pages.size())
			return pages.get(pageIndex).getID();
		return "";
	}

	private static List<ModElementGUIPage> getPages(ModElementGUI<?> editor) {
		try {
			Method getPages = ModElementGUI.class.getDeclaredMethod("getPages");
			getPages.setAccessible(true);
			Object result = getPages.invoke(editor);
			if (!(result instanceof List<?> pageList))
				throw new IllegalStateException("MCreator returned an invalid editor page list.");

			List<ModElementGUIPage> pages = new ArrayList<>(pageList.size());
			for (Object page : pageList) {
				if (!(page instanceof ModElementGUIPage editorPage))
					throw new IllegalStateException("MCreator returned an unknown editor page.");
				pages.add(editorPage);
			}
			return pages;
		} catch (ReflectiveOperationException | RuntimeException exception) {
			throw new IllegalStateException("Could not inspect the editor pages.", exception);
		}
	}

	private static JModElementProgressPanel findPagePanel(Component component, List<ModElementGUIPage> pages) {
		if (component instanceof JModElementProgressPanel pagePanel && pagePanel.getPageCount() == pages.size()
				&& pages.stream().allMatch(page -> page.getComponent().getParent() == pagePanel))
			return pagePanel;
		if (component instanceof Container container) {
			for (Component child : container.getComponents()) {
				JModElementProgressPanel pagePanel = findPagePanel(child, pages);
				if (pagePanel != null)
					return pagePanel;
			}
		}
		return null;
	}

	private static String getCurrentWorkspaceSection(MCreator mcreator) {
		try {
			Field field = AbstractMainWorkspacePanel.class.getDeclaredField(WORKSPACE_PANEL_FIELD);
			field.setAccessible(true);
			Object currentPanel = field.get(mcreator.getWorkspacePanel());
			return currentPanel instanceof AbstractWorkspacePanel
					? currentPanel.getClass().getName()
					: "";
		} catch (ReflectiveOperationException | RuntimeException exception) {
			LOG.warn("Could not read the current workspace section", exception);
			return "";
		}
	}

	private static void restoreWorkspaceSection(MCreator mcreator, String className) {
		if (className.isBlank())
			return;

		try {
			Class<?> panelClass = Class.forName(className);
			if (!AbstractWorkspacePanel.class.isAssignableFrom(panelClass))
				return;

			@SuppressWarnings("unchecked")
			Class<? extends AbstractWorkspacePanel> typedPanelClass =
					(Class<? extends AbstractWorkspacePanel>) panelClass;
			AbstractWorkspacePanel panel = mcreator.getWorkspacePanel().getVerticalTab(typedPanelClass);
			if (panel != null)
				mcreator.getWorkspacePanel().switchToVerticalTab(panel);
		} catch (ClassNotFoundException | RuntimeException exception) {
			LOG.warn("Could not restore workspace section {}", className, exception);
		}
	}

	private static record EditorTabState(String elementName, String pageId) {
	}
}
