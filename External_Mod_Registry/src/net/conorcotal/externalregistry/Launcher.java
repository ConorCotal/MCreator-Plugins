package net.conorcotal.externalregistry;

import net.conorcotal.externalregistry.elements.ExternalRegistryItem;
import net.conorcotal.externalregistry.elements.ExternalRegistryItemGUI;
import net.conorcotal.externalregistry.elements.ExternalRegistryResourcePanel;
import net.mcreator.element.ModElementType;
import net.mcreator.generator.GeneratorFlavor;
import net.mcreator.plugin.JavaPlugin;
import net.mcreator.plugin.Plugin;
import net.mcreator.plugin.events.PreGeneratorsLoadingEvent;
import net.mcreator.plugin.events.workspace.MCreatorLoadedEvent;
import net.mcreator.ui.MCreator;
import net.mcreator.ui.init.L10N;
import net.mcreator.ui.workspace.WorkspacePanel;
import net.mcreator.ui.workspace.resources.WorkspacePanelResources;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.swing.SwingUtilities;

import static net.mcreator.element.ModElementTypeLoader.register;
import static net.mcreator.generator.GeneratorFlavor.BaseLanguage.JAVA;

public class Launcher extends JavaPlugin {

	private static final Logger LOG = LogManager.getLogger("External Mod Registry");

	public static ModElementType<?> EXTERNAL_REGISTRY_ITEM;

	public Launcher(Plugin plugin) {
		super(plugin);

		addListener(PreGeneratorsLoadingEvent.class, event -> EXTERNAL_REGISTRY_ITEM = register(
				new ModElementType<>("externalregistryitem", "item", 'E', ExternalRegistryItemGUI::new,
						ExternalRegistryItem.class)
		).coveredOn(GeneratorFlavor.baseLanguage(JAVA)));

		addListener(MCreatorLoadedEvent.class, event ->
				SwingUtilities.invokeLater(() -> addResourcesTab(event.getMCreator())));
	}

	private void addResourcesTab(MCreator mcreator) {
		if (!(mcreator.getWorkspacePanel() instanceof WorkspacePanel workspacePanel)) {
			LOG.warn("Could not add the external mod registry tab: unsupported workspace panel");
			return;
		}

		WorkspacePanelResources resourcesPanel = workspacePanel.resourcesPan;
		if (resourcesPanel.getResourcePanel(ExternalRegistryResourcePanel.class) != null)
			return;

		resourcesPanel.addResourcesTab(L10N.t("workspace.resources.tab.external_mods"),
				new ExternalRegistryResourcePanel(workspacePanel));
		resourcesPanel.reloadElements();
	}
}
