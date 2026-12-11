package net.conorcotal.externalregistry.elements;

import net.conorcotal.externalregistry.Launcher;
import net.mcreator.ui.MCreator;
import net.mcreator.ui.component.util.ComponentUtils;
import net.mcreator.ui.init.L10N;
import net.mcreator.ui.modgui.ModElementGUI;
import net.mcreator.ui.validation.AggregatedValidationResult;
import net.mcreator.workspace.elements.ModElement;

import javax.annotation.Nullable;
import javax.swing.*;
import java.awt.*;
import java.io.File;
import java.net.URI;
import java.util.concurrent.ExecutionException;

public class ExternalRegistryItemGUI extends ModElementGUI<ExternalRegistryItem> {
	private final JTextField registryName = new JTextField();
	private final JTextField displayName = new JTextField();
	private final JComboBox<String> entryType = new JComboBox<>(new String[] { "item", "block" });
	private final JLabel iconPreview = new JLabel();
	private final JLabel status = new JLabel(" ");
	private final JButton fetchIcon = L10N.button("elementgui.externalregistryitem.fetch_icon");

	public ExternalRegistryItemGUI(MCreator mcreator, ModElement modElement, boolean editingMode) {
		super(mcreator, modElement, editingMode);
		initGUI();
		finalizeGUI();
	}

	@Override
	protected void initGUI() {
		setOpaque(false);
		ComponentUtils.deriveFont(registryName, 16);
		ComponentUtils.deriveFont(displayName, 16);

		JPanel fields = new JPanel(new GridLayout(3, 2, 6, 6));
		fields.setOpaque(false);
		fields.add(L10N.label("elementgui.externalregistryitem.registry_name"));
		fields.add(registryName);
		fields.add(L10N.label("elementgui.externalregistryitem.entry_type"));
		fields.add(entryType);
		fields.add(L10N.label("elementgui.externalregistryitem.display_name"));
		fields.add(displayName);

		JPanel iconPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 4));
		iconPanel.setOpaque(false);
		iconPreview.setPreferredSize(new Dimension(48, 48));
		iconPanel.add(iconPreview);
		iconPanel.add(fetchIcon);
		iconPanel.add(status);

		fetchIcon.addActionListener(event -> fetchIcon());

		JPanel content = new JPanel(new BorderLayout(0, 12));
		content.setOpaque(false);
		content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
		content.add(fields, BorderLayout.NORTH);
		content.add(iconPanel, BorderLayout.CENTER);
		addPage(content, false);
	}

	private void fetchIcon() {
		String id = registryName.getText().trim();
		if (!RegistryId.isValid(id)) {
			JOptionPane.showMessageDialog(this, L10N.t("elementgui.externalregistryitem.invalid_registry_name"),
					L10N.t("elementgui.externalregistryitem.fetch_icon"), JOptionPane.ERROR_MESSAGE);
			return;
		}

		fetchIcon.setEnabled(false);
		status.setText(L10N.t("elementgui.externalregistryitem.searching"));

		new SwingWorker<File, Void>() {
			@Override
			protected File doInBackground() throws Exception {
				return ExternalIconCache.fetch(
						mcreator.getWorkspace().getWorkspaceFolder(),
						mcreator.getWorkspace().getFolderManager().getModsDir(),
						mcreator.getWorkspace().getFolderManager().getWorkspaceCacheDir(), id);
			}

			@Override
			protected void done() {
				fetchIcon.setEnabled(true);
				try {
					File icon = get();
					iconPreview.setIcon(new ImageIcon(icon.getAbsolutePath()));
					status.setText(L10N.t("elementgui.externalregistryitem.icon_loaded"));
				} catch (InterruptedException exception) {
					Thread.currentThread().interrupt();
					status.setText(L10N.t("elementgui.externalregistryitem.icon_failed"));
					JOptionPane.showMessageDialog(ExternalRegistryItemGUI.this, exception.getMessage(),
							L10N.t("elementgui.externalregistryitem.fetch_icon"), JOptionPane.ERROR_MESSAGE);
				} catch (ExecutionException exception) {
					Throwable cause = exception.getCause();
					status.setText(L10N.t("elementgui.externalregistryitem.icon_failed"));
					JOptionPane.showMessageDialog(ExternalRegistryItemGUI.this,
							cause == null ? exception.getMessage() : cause.getMessage(),
							L10N.t("elementgui.externalregistryitem.fetch_icon"), JOptionPane.ERROR_MESSAGE);
				}
			}
		}.execute();
	}

	@Override
	protected AggregatedValidationResult getAdditionalValidationResult(ExternalRegistryItem element) {
		String id = registryName.getText().trim();
		if (!RegistryId.isValid(id))
			return new AggregatedValidationResult.FAIL(L10N.t(
					"elementgui.externalregistryitem.invalid_registry_name"));
		if (!"item".equals(entryType.getSelectedItem()) && !"block".equals(entryType.getSelectedItem()))
			return new AggregatedValidationResult.FAIL(L10N.t("elementgui.externalregistryitem.invalid_entry_type"));

		boolean duplicate = mcreator.getWorkspace().getModElements().stream()
				.filter(candidate -> candidate.getType().equals(Launcher.EXTERNAL_REGISTRY_ITEM))
				.filter(candidate -> candidate != getModElement())
				.map(candidate -> (ExternalRegistryItem) candidate.getGeneratableElement())
				.anyMatch(candidate -> id.equals(candidate.registryName));
		if (duplicate)
			return new AggregatedValidationResult.FAIL(L10N.t("elementgui.externalregistryitem.duplicate"));
		return new AggregatedValidationResult.PASS();
	}

	@Override
	public void openInEditingMode(ExternalRegistryItem element) {
		registryName.setText(element.registryName);
		displayName.setText(element.displayName);
		entryType.setSelectedItem(element.entryType);
		ImageIcon icon = ExternalIconCache.loadCached(
				mcreator.getWorkspace().getFolderManager().getWorkspaceCacheDir(), element.registryName);
		if (icon != null)
			iconPreview.setIcon(icon);
	}

	@Override
	public ExternalRegistryItem getElementFromGUI() {
		ExternalRegistryItem element = new ExternalRegistryItem(modElement);
		element.registryName = registryName.getText().trim();
		element.displayName = displayName.getText().trim();
		element.entryType = (String) entryType.getSelectedItem();
		return element;
	}

	@Override
	@Nullable
	public URI contextURL() {
		return null;
	}
}
