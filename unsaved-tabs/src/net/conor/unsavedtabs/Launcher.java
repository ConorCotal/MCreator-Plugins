package net.conor.unsavedtabs;

import com.google.gson.JsonElement;
import net.mcreator.plugin.JavaPlugin;
import net.mcreator.plugin.Plugin;
import net.mcreator.plugin.events.ui.TabEvent;
import net.mcreator.ui.MCreatorTabs;
import net.mcreator.ui.blockly.BlocklyPanel;
import net.mcreator.ui.modgui.ModElementGUI;
import net.mcreator.workspace.WorkspaceFileManager;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.swing.ImageIcon;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

public class Launcher extends JavaPlugin {
	private static final Logger LOG = LogManager.getLogger("UnsavedTabs");
	private static final int CHECK_INTERVAL_MS = 250;

	private final Field changedField;
	private final Map<MCreatorTabs.Tab, TrackedTab> trackedTabs = new IdentityHashMap<>();

	public Launcher(Plugin plugin) {
		super(plugin);

		try {
			changedField = ModElementGUI.class.getDeclaredField("changed");
			changedField.setAccessible(true);
		} catch (NoSuchFieldException exception) {
			throw new IllegalStateException("This MCreator version does not expose the expected editor change state.",
					exception);
		}

		addListener(TabEvent.Added.class, event -> SwingUtilities.invokeLater(() -> trackTab(event.getTab())));
		addListener(TabEvent.Closed.class, event -> SwingUtilities.invokeLater(() -> stopTracking(event.getTab())));

		LOG.info("Unsaved Tabs plugin was loaded");
	}

	private void trackTab(MCreatorTabs.Tab tab) {
		if (tab == null || trackedTabs.containsKey(tab) || !(tab.getContent() instanceof ModElementGUI<?> editor))
			return;

		TrackedTab trackedTab = new TrackedTab(tab, editor);
		trackedTab.timer = new Timer(CHECK_INTERVAL_MS, event -> updateTab(trackedTab));
		trackedTab.timer.setCoalesce(true);
		trackedTabs.put(tab, trackedTab);
		initializeTracking(trackedTab);
		trackedTab.timer.start();
	}

	private void updateTab(TrackedTab trackedTab) {
		if (!trackedTab.initialized)
			return;

		try {
			boolean isDirty = changedField.getBoolean(trackedTab.editor);
			if (isDirty && !trackedTab.hasUnsavedChanges) {
				if (trackedTab.stateSnapshot == null
						|| trackedTab.stateSnapshot.equals(captureEditorState(trackedTab.editor))) {
					changedField.setBoolean(trackedTab.editor, false);
					isDirty = false;
				} else {
					trackedTab.hasUnsavedChanges = true;
				}
			} else if (!isDirty && trackedTab.hasUnsavedChanges) {
				trackedTab.stateSnapshot = captureEditorState(trackedTab.editor);
				trackedTab.hasUnsavedChanges = false;
			}

			if (trackedTab.isDirty != isDirty) {
				ImageIcon icon = trackedTab.editor.getViewIcon();
				trackedTab.tab.setIcon(isDirty ? createDirtyIcon() : icon);
				trackedTab.isDirty = isDirty;
			}
		} catch (IllegalAccessException exception) {
			stopTracking(trackedTab.tab);
			LOG.error("Could not read the unsaved state for tab {}", trackedTab.originalTitle, exception);
		} catch (RuntimeException exception) {
			stopTracking(trackedTab.tab);
			LOG.error("Could not compare the saved state for tab {}", trackedTab.originalTitle, exception);
		}
	}

	private void initializeTracking(TrackedTab trackedTab) {
		List<BlocklyPanel> blocklyPanels = new ArrayList<>();
		findBlocklyPanels(trackedTab.editor, blocklyPanels);
		if (blocklyPanels.isEmpty()) {
			finishInitialization(trackedTab);
			return;
		}

		AtomicInteger pendingPanels = new AtomicInteger(blocklyPanels.size());
		for (BlocklyPanel panel : blocklyPanels) {
			panel.addTaskToRunAfterLoaded(() -> SwingUtilities.invokeLater(() -> {
				if (pendingPanels.decrementAndGet() == 0)
					finishInitialization(trackedTab);
			}));
		}
	}

	private static void findBlocklyPanels(Container container, List<BlocklyPanel> result) {
		for (Component component : container.getComponents()) {
			if (component instanceof BlocklyPanel blocklyPanel)
				result.add(blocklyPanel);
			else if (component instanceof Container child)
				findBlocklyPanels(child, result);
		}
	}

	private void finishInitialization(TrackedTab trackedTab) {
		if (trackedTabs.get(trackedTab.tab) != trackedTab)
			return;

		try {
			trackedTab.stateSnapshot = captureEditorState(trackedTab.editor);
			trackedTab.hasUnsavedChanges = !trackedTab.editor.isEditingMode();
			trackedTab.initialized = true;
			updateTab(trackedTab);
		} catch (RuntimeException exception) {
			stopTracking(trackedTab.tab);
			LOG.error("Could not capture initial state for tab {}", trackedTab.originalTitle, exception);
		}
	}

	private static JsonElement captureEditorState(ModElementGUI<?> editor) {
		return WorkspaceFileManager.gson.toJsonTree(editor.getElementFromGUI());
	}

	private void stopTracking(MCreatorTabs.Tab tab) {
		TrackedTab trackedTab = trackedTabs.remove(tab);
		if (trackedTab != null)
			trackedTab.timer.stop();
	}

	private static ImageIcon createDirtyIcon() {
		BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphics = image.createGraphics();
		graphics.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		graphics.setColor(new Color(235, 50, 60));
		graphics.fillOval(5, 5, 6, 6);
		graphics.dispose();
		return new ImageIcon(image);
	}

	private static final class TrackedTab {
		private final MCreatorTabs.Tab tab;
		private final ModElementGUI<?> editor;
		private final String originalTitle;
		private boolean isDirty;
		private boolean initialized;
		private boolean hasUnsavedChanges;
		private JsonElement stateSnapshot;
		private Timer timer;

		private TrackedTab(MCreatorTabs.Tab tab, ModElementGUI<?> editor) {
			this.tab = tab;
			this.editor = editor;
			this.originalTitle = tab.getText();
		}
	}
}
