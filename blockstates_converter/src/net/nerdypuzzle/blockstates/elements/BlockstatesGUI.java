package net.nerdypuzzle.blockstates.elements;

import net.nerdypuzzle.blockstates.parts.JBlockstateList;
import net.nerdypuzzle.blockstates.parts.PluginElementTypes;
import net.mcreator.element.ModElementType;
import net.mcreator.ui.MCreator;
import net.mcreator.ui.component.JEmptyBox;
import net.mcreator.ui.component.SearchableComboBox;
import net.mcreator.ui.component.util.ComboBoxUtil;
import net.mcreator.ui.component.util.ComponentUtils;
import net.mcreator.ui.component.util.PanelUtils;
import net.mcreator.ui.help.HelpUtils;
import net.mcreator.ui.init.L10N;
import net.mcreator.ui.modgui.ModElementGUI;
import net.mcreator.ui.validation.AggregatedValidationResult;
import net.mcreator.ui.validation.ValidationResult;
import net.mcreator.workspace.elements.ModElement;

import javax.annotation.Nullable;
import javax.swing.*;
import java.awt.*;
import java.net.URI;
import java.util.List;
import java.util.stream.Collectors;

public class BlockstatesGUI extends ModElementGUI<Blockstates> {
    private final SearchableComboBox<String> block;
    private JBlockstateList blockstateList;

    public BlockstatesGUI(MCreator mcreator, ModElement modElement, boolean editingMode) {
        super(mcreator, modElement, editingMode);
        block = new SearchableComboBox<>();
        initGUI();
        finalizeGUI();
    }

    @Override
    protected void initGUI() {
        ComponentUtils.deriveFont(block, 16);
        setOpaque(false);
        blockstateList = new JBlockstateList(mcreator, this);

        JPanel northPanel = new JPanel(new GridLayout(1, 2, 0, 2));
        northPanel.setOpaque(false);
        northPanel.add(HelpUtils.wrapWithHelpButton(withEntry("blockstates/block"),
                L10N.label("elementgui.blockstates.block")));
        northPanel.add(block);

        JComponent mainEditor = PanelUtils.northAndCenterElement(new JEmptyBox(), blockstateList);
        mainEditor.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        JPanel pane = new JPanel(new BorderLayout());
        pane.setOpaque(false);
        pane.add(PanelUtils.northAndCenterElement(PanelUtils.join(0, northPanel), mainEditor));
        addPage(pane, false);
    }

    private boolean blockAlreadyHasBlockstates() {
        if (block.getSelectedItem() == null) return false;
        return mcreator.getWorkspace().getModElements().stream()
                .filter(e -> e.getType() == PluginElementTypes.BLOCKSTATES && e != getModElement())
                .map(e -> (Blockstates) e.getGeneratableElement())
                .anyMatch(e -> block.getSelectedItem().equals(e.block));
    }

    @Override
    public void reloadDataLists() {
        super.reloadDataLists();
        ComboBoxUtil.updateComboBoxContents(block,
                mcreator.getWorkspace().getModElements().stream()
                        .filter(e -> e.getType() == ModElementType.BLOCK)
                        .map(ModElement::getName)
                        .collect(Collectors.toList()));
        blockstateList.reloadDataLists();
    }

    @Override
    protected void afterGeneratableElementStored() {
        ModElement target = mcreator.getWorkspace().getModElementByName(block.getSelectedItem());
        if (target != null) {
            try {
                mcreator.getGenerator().generateElement(target.getGeneratableElement(), true);
            } catch (Exception exception) {
                throw new RuntimeException("Failed to regenerate block after blockstates conversion", exception);
            }
        }
    }

    @Override
    protected AggregatedValidationResult getAdditionalValidationResult(Blockstates element) {
        if (block.getSelectedItem() == null)
            return new AggregatedValidationResult.FAIL(L10N.t("elementgui.blockstates.needs_block"));
        if (blockstateList.getEntries().isEmpty())
            return new AggregatedValidationResult.FAIL(L10N.t("elementgui.blockstates.needs_blockstates"));
        if (blockAlreadyHasBlockstates())
            return new AggregatedValidationResult.FAIL(L10N.t("elementgui.blockstates.already_exists"));
        return blockstateList.getValidationResult();
    }

    @Override
    public void openInEditingMode(Blockstates blockstates) {
        block.setSelectedItem(blockstates.block);
        blockstateList.setEntries(blockstates.blockstateList);
    }

    @Override
    public Blockstates getElementFromGUI() {
        Blockstates blockstates = new Blockstates(modElement);
        blockstates.block = block.getSelectedItem();
        blockstates.blockstateList = blockstateList.getEntries();
        return blockstates;
    }

    @Override
    @Nullable
    public URI contextURL() {
        return null;
    }
}
