package net.nerdypuzzle.blockstates.parts;

import net.mcreator.ui.MCreator;
import net.mcreator.ui.component.SearchableComboBox;
import net.mcreator.ui.component.entries.JSimpleListEntry;
import net.mcreator.ui.component.util.ComboBoxUtil;
import net.mcreator.ui.component.util.ComponentUtils;
import net.mcreator.ui.component.util.PanelUtils;
import net.mcreator.ui.dialogs.TypedTextureSelectorDialog;
import net.mcreator.ui.help.HelpUtils;
import net.mcreator.ui.help.IHelpContext;
import net.mcreator.ui.init.L10N;
import net.mcreator.ui.laf.renderer.ModelComboBoxRenderer;
import net.mcreator.ui.laf.themes.Theme;
import net.mcreator.ui.minecraft.TextureSelectionButton;
import net.mcreator.ui.minecraft.boundingboxes.JBoundingBoxList;
import net.mcreator.ui.validation.IValidable;
import net.mcreator.ui.validation.ValidationGroup;
import net.mcreator.ui.validation.ValidationResult;
import net.mcreator.ui.validation.Validator;
import net.mcreator.ui.validation.validators.NonEmptyValidator;
import net.mcreator.ui.workspace.resources.TextureType;
import net.mcreator.util.ListUtils;
import net.mcreator.workspace.Workspace;
import net.mcreator.workspace.resources.Model;
import net.nerdypuzzle.blockstates.elements.Blockstates;

import javax.swing.*;
import java.awt.*;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

public class JBlockstateListEntry extends JSimpleListEntry<Blockstates.BlockstateListEntry> implements IValidable {
    private final Workspace workspace;
    private final ValidationGroup validationGroup = new ValidationGroup();
    private final TextureSelectionButton texture;
    private final TextureSelectionButton textureTop;
    private final TextureSelectionButton textureLeft;
    private final TextureSelectionButton textureFront;
    private final TextureSelectionButton textureRight;
    private final TextureSelectionButton textureBack;
    private final TextureSelectionButton particleTexture;
    private final Model normal;
    private final Model singleTexture;
    private final Model cross;
    private final Model crop;
    private final SearchableComboBox<Model> renderType;
    private Validator validator;
    private final JSpinner luminance;
    private final JBoundingBoxList boundingBoxList;
    private final int index;

    public JBlockstateListEntry(MCreator mcreator, IHelpContext gui, JPanel parent,
                                List<JBlockstateListEntry> entryList, int index) {
        super(parent, entryList);
        this.index = index;
        workspace = mcreator.getWorkspace();
        line.setOpaque(false);

        normal = new Model.BuiltInModel("Normal");
        singleTexture = new Model.BuiltInModel("Single texture");
        cross = new Model.BuiltInModel("Cross model");
        crop = new Model.BuiltInModel("Crop model");
        renderType = new SearchableComboBox<>(new Model[]{normal, singleTexture, cross, crop});
        renderType.addActionListener(e -> updateTextureOptions());
        ComponentUtils.deriveFont(renderType, 16);
        renderType.setPreferredSize(new Dimension(320, 42));
        renderType.setRenderer(new ModelComboBoxRenderer());
        luminance = new JSpinner(new SpinnerNumberModel(0, 0, 15, 1));
        boundingBoxList = new JBoundingBoxList(mcreator, gui, renderType::getSelectedItem);
        renderType.addActionListener(e -> {
            if (renderType.getSelectedItem() != null) boundingBoxList.modelChanged();
        });

        JPanel destal = new JPanel(new GridLayout(3, 4));
        destal.setOpaque(false);
        texture = new TextureSelectionButton(new TypedTextureSelectorDialog(mcreator, TextureType.BLOCK)).setFlipUV(true);
        textureTop = new TextureSelectionButton(new TypedTextureSelectorDialog(mcreator, TextureType.BLOCK)).setFlipUV(true);
        textureLeft = new TextureSelectionButton(new TypedTextureSelectorDialog(mcreator, TextureType.BLOCK));
        textureFront = new TextureSelectionButton(new TypedTextureSelectorDialog(mcreator, TextureType.BLOCK));
        textureRight = new TextureSelectionButton(new TypedTextureSelectorDialog(mcreator, TextureType.BLOCK));
        textureBack = new TextureSelectionButton(new TypedTextureSelectorDialog(mcreator, TextureType.BLOCK));
        particleTexture = new TextureSelectionButton(new TypedTextureSelectorDialog(mcreator, TextureType.BLOCK), 32);
        particleTexture.setOpaque(false);

        for (TextureSelectionButton button : new TextureSelectionButton[]{texture, textureTop, textureLeft, textureFront, textureRight, textureBack}) {
            button.setOpaque(false);
        }
        destal.add(new JLabel());
        destal.add(ComponentUtils.squareAndBorder(textureTop, L10N.t("elementgui.block.texture_place_top")));
        destal.add(new JLabel());
        destal.add(new JLabel());
        destal.add(ComponentUtils.squareAndBorder(textureLeft, new Color(126, 196, 255),
                L10N.t("elementgui.block.texture_place_left_overlay")));
        destal.add(ComponentUtils.squareAndBorder(textureFront, L10N.t("elementgui.block.texture_place_front_side")));
        destal.add(ComponentUtils.squareAndBorder(textureRight, L10N.t("elementgui.block.texture_place_right")));
        destal.add(ComponentUtils.squareAndBorder(textureBack, L10N.t("elementgui.block.texture_place_back")));
        textureLeft.addTextureSelectedListener(event -> {
            if (!texture.hasTexture() && !textureTop.hasTexture() && !textureBack.hasTexture()
                    && !textureFront.hasTexture() && !textureRight.hasTexture()) {
                texture.setTexture(textureLeft.getTextureHolder());
                textureTop.setTexture(textureLeft.getTextureHolder());
                textureBack.setTexture(textureLeft.getTextureHolder());
                textureFront.setTexture(textureLeft.getTextureHolder());
                textureRight.setTexture(textureLeft.getTextureHolder());
            }
        });
        destal.add(new JLabel());
        destal.add(ComponentUtils.squareAndBorder(texture, new Color(125, 255, 174),
                L10N.t("elementgui.block.texture_place_bottom_main")));
        destal.add(new JLabel());
        destal.add(new JLabel());

        JPanel texturePanel = PanelUtils.totalCenterInPanel(destal);
        texturePanel.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(Theme.current().getForegroundColor(), 1),
                L10N.t("elementgui.block.block_textures"), 0, 0,
                getFont().deriveFont(12f), Theme.current().getForegroundColor()));

        JPanel properties = new JPanel(new GridLayout(3, 2, 0, 2));
        properties.setOpaque(false);
        properties.add(HelpUtils.wrapWithHelpButton(gui.withEntry("block/model"),
                L10N.label("elementgui.block.model")));
        properties.add(renderType);
        properties.add(HelpUtils.wrapWithHelpButton(gui.withEntry("block/particle_texture"),
                L10N.label("elementgui.block.particle_texture")));
        properties.add(particleTexture);
        properties.add(HelpUtils.wrapWithHelpButton(gui.withEntry("block/luminance"),
                L10N.label("elementgui.common.luminance")));
        properties.add(luminance);
        properties.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(Theme.current().getForegroundColor(), 1),
                L10N.t("elementgui.blockstates.model"), 0, 0,
                getFont().deriveFont(12f), Theme.current().getForegroundColor()));

        boundingBoxList.setPreferredSize(new Dimension(200, 170));
        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        top.add("Center", texturePanel);
        top.add("East", PanelUtils.pullElementUp(PanelUtils.northAndCenterElement(properties, boundingBoxList)));
        top.setBorder(BorderFactory.createTitledBorder(
                BorderFactory.createLineBorder(Theme.current().getForegroundColor(), 1),
                L10N.t("elementgui.blockstates.blockstate") + " " + index, 0, 0,
                getFont().deriveFont(12f), Theme.current().getForegroundColor()));
        line.add(PanelUtils.totalCenterInPanel(top));

        texture.setValidator(new NonEmptyValidator(texture,
                L10N.t("elementgui.block.texture_empty")));
        validationGroup.addValidationElement(texture);
    }

    private void updateTextureOptions() {
        textureTop.setVisible(false);
        textureLeft.setVisible(false);
        textureFront.setVisible(false);
        textureRight.setVisible(false);
        textureBack.setVisible(false);
        if (normal.equals(renderType.getSelectedItem())) {
            textureTop.setVisible(true);
            textureLeft.setVisible(true);
            textureFront.setVisible(true);
            textureRight.setVisible(true);
            textureBack.setVisible(true);
        }
    }

    @Override
    public void reloadDataLists() {
        super.reloadDataLists();
        ComboBoxUtil.updateComboBoxContents(renderType,
                ListUtils.merge(Arrays.asList(normal, singleTexture, cross, crop),
                        Model.getModelsWithTextureMaps(workspace).stream()
                                .filter(m -> m.getType() == Model.Type.JSON
                                        || m.getType() == Model.Type.OBJ
                                        || m.getType() == Model.Type.JAVA)
                                .collect(Collectors.toList())),
                normal);
    }

    @Override
    protected void setEntryEnabled(boolean enabled) {
    }

    @Override
    public ValidationResult getValidationStatus() {
        if (!validationGroup.validateIsErrorFree()) {
            return new ValidationResult(ValidationResult.Type.ERROR,
                    validationGroup.getValidationProblemMessages().get(0));
        }
        return ValidationResult.PASSED;
    }

    @Override
    public void setValidator(Validator validator) {
        this.validator = validator;
    }

    @Override
    public Validator getValidator() {
        return validator;
    }

    @Override
    public Blockstates.BlockstateListEntry getEntry() {
        Blockstates.BlockstateListEntry entry = new Blockstates.BlockstateListEntry();
        Model model = Objects.requireNonNull(renderType.getSelectedItem());
        entry.renderType = 0;
        if (model.getType() == Model.Type.JSON) entry.renderType = 2;
        else if (model.getType() == Model.Type.OBJ) entry.renderType = 3;
        else if (model.getType() == Model.Type.JAVA) entry.renderType = 4;
        else if (model.equals(normal)) entry.renderType = 10;
        else if (model.equals(singleTexture)) entry.renderType = 11;
        else if (model.equals(cross)) entry.renderType = 12;
        else if (model.equals(crop)) entry.renderType = 13;
        entry.customModelName = model.getReadableName();
        entry.particleTexture = particleTexture.getTextureHolder();
        entry.texture = texture.getTextureHolder();
        entry.textureTop = textureTop.getTextureHolder();
        entry.textureLeft = textureLeft.getTextureHolder();
        entry.textureFront = textureFront.getTextureHolder();
        entry.textureRight = textureRight.getTextureHolder();
        entry.textureBack = textureBack.getTextureHolder();
        entry.luminance = (Integer) luminance.getValue();
        entry.boundingBoxes = boundingBoxList.getEntries();
        return entry;
    }

    @Override
    public void setEntry(Blockstates.BlockstateListEntry e) {
        Model model = e.getItemModel(workspace);
        if (model != null) renderType.setSelectedItem(model);
        particleTexture.setTexture(e.particleTexture);
        texture.setTexture(e.texture);
        textureTop.setTexture(e.textureTop);
        textureLeft.setTexture(e.textureLeft);
        textureFront.setTexture(e.textureFront);
        textureRight.setTexture(e.textureRight);
        textureBack.setTexture(e.textureBack);
        luminance.setValue(e.luminance);
        boundingBoxList.setEntries(e.boundingBoxes);
        updateTextureOptions();
    }
}
