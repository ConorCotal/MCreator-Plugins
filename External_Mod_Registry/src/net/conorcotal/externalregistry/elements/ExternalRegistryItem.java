package net.conorcotal.externalregistry.elements;

import net.mcreator.element.GeneratableElement;
import net.mcreator.element.types.interfaces.IMCItemProvider;
import net.mcreator.generator.mapping.NameMapper;
import net.mcreator.minecraft.DataListEntry;
import net.mcreator.minecraft.MCItem;
import net.mcreator.workspace.Workspace;
import net.mcreator.workspace.elements.ModElement;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import javax.swing.*;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public class ExternalRegistryItem extends GeneratableElement implements IMCItemProvider {

	private static final Logger LOG = LogManager.getLogger("External Mod Registry");
	private static final Set<String> MISSING_ICON_WARNINGS = ConcurrentHashMap.newKeySet();

	public String registryName = "";
	public String displayName = "";
	public String entryType = "item";

	public ExternalRegistryItem(ModElement element) {
		super(element);
	}

	public String getRegistryName() {
		return registryName;
	}

	public String getEntryType() {
		return entryType;
	}

	@Override
	public List<MCItem> providedMCItems() {
		if (!RegistryId.isValid(registryName) || !Set.of("item", "block").contains(entryType)) {
			LOG.warn("Ignoring invalid external registry element {}", getModElement().getName());
			return List.of();
		}

		DataListEntry.Dummy entry = new DataListEntry.Dummy(NameMapper.MCREATOR_PREFIX + getModElement().getName());
		entry.setReadableName(displayName == null || displayName.isBlank() ? registryName : displayName);
		entry.setType(entryType);

		Workspace workspace = getModElement().getWorkspace();
		ImageIcon icon = ExternalIconCache.loadCached(workspace.getFolderManager().getWorkspaceCacheDir(), registryName);
		if (icon == null) {
			if (MISSING_ICON_WARNINGS.add(registryName))
				LOG.warn("No cached icon for external registry entry {}; use the fetch button in its editor",
						registryName);
			icon = MCItem.EXTERNAL_ICON;
		}

		return List.of(new ExternalMCItem(entry, icon));
	}

	@Override
	public ImageIcon getIconForMCItem(Workspace workspace, String suffix) {
		return ExternalIconCache.loadCached(workspace.getFolderManager().getWorkspaceCacheDir(), registryName);
	}

	private static final class ExternalMCItem extends MCItem {
		private final ImageIcon icon;

		private ExternalMCItem(DataListEntry entry, ImageIcon icon) {
			super(entry);
			this.icon = icon;
		}

		@Override
		public ImageIcon getIcon() {
			return icon;
		}

		@Override
		public boolean isSupportedInWorkspace(Workspace workspace) {
			return true;
		}
	}
}
