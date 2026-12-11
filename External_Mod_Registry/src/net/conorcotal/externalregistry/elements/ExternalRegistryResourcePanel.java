package net.conorcotal.externalregistry.elements;

import net.conorcotal.externalregistry.Launcher;
import net.mcreator.element.GeneratableElement;
import net.mcreator.minecraft.MCItem;
import net.mcreator.ui.MCreator;
import net.mcreator.ui.component.TransparentToolBar;
import net.mcreator.ui.dialogs.NewModElementDialog;
import net.mcreator.ui.init.L10N;
import net.mcreator.ui.init.UIRES;
import net.mcreator.ui.laf.themes.Theme;
import net.mcreator.ui.modgui.ModElementGUI;
import net.mcreator.ui.workspace.AbstractWorkspacePanel;
import net.mcreator.ui.workspace.IReloadableFilterable;
import net.mcreator.ui.workspace.WorkspacePanel;
import net.mcreator.workspace.elements.ModElement;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.Comparator;

public class ExternalRegistryResourcePanel extends JPanel implements IReloadableFilterable {
	private static final Logger LOG = LogManager.getLogger("External Mod Registry");

	private final WorkspacePanel workspacePanel;
	private final DefaultListModel<ExternalEntry> entries = new DefaultListModel<>();
	private final JList<ExternalEntry> entryList = new JList<>(entries);

	public ExternalRegistryResourcePanel(WorkspacePanel workspacePanel) {
		super(new BorderLayout());
		this.workspacePanel = workspacePanel;

		entryList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
		entryList.setCellRenderer(new ExternalEntryRenderer());
		entryList.addMouseListener(new MouseAdapter() {
			@Override
			public void mouseClicked(MouseEvent event) {
				if (event.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(event))
					editSelected();
			}
		});

		JScrollPane scrollPane = new JScrollPane(entryList);
		scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
		add(scrollPane, BorderLayout.CENTER);

		TransparentToolBar toolbar = new TransparentToolBar();
		toolbar.setBorder(BorderFactory.createEmptyBorder(3, 5, 3, 0));
		toolbar.add(AbstractWorkspacePanel.createToolBarButton(
				"workspace.resources.external_registry.create", UIRES.get("16px.add"), _ -> createEntry()));
		toolbar.add(AbstractWorkspacePanel.createToolBarButton(
				"workspace.resources.external_registry.edit", UIRES.get("16px.edit"), _ -> editSelected()));
		toolbar.add(AbstractWorkspacePanel.createToolBarButton(
				"workspace.resources.external_registry.refresh", null, _ -> reloadElements()));
		add(toolbar, BorderLayout.NORTH);
	}

	private void createEntry() {
		MCreator mcreator = workspacePanel.getMCreator();
		if (Launcher.EXTERNAL_REGISTRY_ITEM == null) {
			LOG.error("Cannot create an external registry entry because its mod element type is not registered");
			JOptionPane.showMessageDialog(mcreator, L10N.t("workspace.resources.external_registry.unavailable"),
					L10N.t("workspace.resources.tab.external_mods"), JOptionPane.ERROR_MESSAGE);
			return;
		}

		NewModElementDialog.showNameDialog(mcreator, Launcher.EXTERNAL_REGISTRY_ITEM);
	}

	private void editSelected() {
		ExternalEntry selected = entryList.getSelectedValue();
		if (selected == null)
			return;

		ModElementGUI<?> editor = selected.element().getType()
				.getModElementGUI(workspacePanel.getMCreator(), selected.element(), true);
		if (editor == null) {
			LOG.warn("Could not open editor for external registry entry {}", selected.element().getName());
			return;
		}
		editor.showView();
	}

	@Override
	public void reloadElements() {
		entries.clear();
		workspacePanel.getMCreator().getWorkspace().getModElements().stream()
				.filter(element -> element.getType() == Launcher.EXTERNAL_REGISTRY_ITEM)
				.sorted(Comparator.comparing(ModElement::getName, String.CASE_INSENSITIVE_ORDER))
				.forEach(element -> {
					GeneratableElement generatableElement = element.getGeneratableElement();
					if (generatableElement instanceof ExternalRegistryItem externalItem) {
						entries.addElement(new ExternalEntry(element, externalItem));
					} else {
						LOG.warn("Could not load external registry entry {}", element.getName());
					}
				});
	}

	@Override
	public void refilterElements() {
	}

	private record ExternalEntry(ModElement element, ExternalRegistryItem externalItem) {
	}

	private final class ExternalEntryRenderer extends JLabel implements ListCellRenderer<ExternalEntry> {
		private ExternalEntryRenderer() {
			setOpaque(true);
			setBorder(BorderFactory.createEmptyBorder(5, 9, 5, 9));
		}

		@Override
		public Component getListCellRendererComponent(JList<? extends ExternalEntry> list, ExternalEntry entry, int index,
				boolean isSelected, boolean cellHasFocus) {
			ExternalRegistryItem item = entry.externalItem();
			String label = item.displayName == null || item.displayName.isBlank()
					? item.registryName : item.displayName + " (" + item.registryName + ")";
			setText(label + " [" + item.entryType + "]");
			setToolTipText(item.registryName);
			ImageIcon icon = ExternalIconCache.loadCached(
					workspacePanel.getMCreator().getWorkspace().getFolderManager().getWorkspaceCacheDir(),
					item.registryName);
			setIcon(icon == null ? MCItem.EXTERNAL_ICON : icon);
			setBackground(isSelected ? Theme.current().getAltBackgroundColor() : Theme.current().getBackgroundColor());
			setForeground(Theme.current().getForegroundColor());
			return this;
		}
	}
}
