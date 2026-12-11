package net.nerdypuzzle.blockstates;

import net.mcreator.element.types.Block;
import net.mcreator.element.ModElementType;
import net.mcreator.element.types.Procedure;
import net.mcreator.plugin.JavaPlugin;
import net.mcreator.plugin.Plugin;
import net.mcreator.plugin.events.PreGeneratorsLoadingEvent;
import net.mcreator.plugin.events.workspace.MCreatorLoadedEvent;
import net.mcreator.ui.minecraft.states.PropertyData;
import net.mcreator.ui.minecraft.states.PropertyData.IntegerType;
import net.mcreator.ui.minecraft.states.PropertyDataWithValue;
import net.mcreator.ui.minecraft.states.StateMap;
import net.mcreator.workspace.Workspace;
import net.mcreator.workspace.elements.ModElement;
import net.nerdypuzzle.blockstates.elements.Blockstates;
import net.nerdypuzzle.blockstates.parts.PluginElementTypes;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.util.List;

public class Launcher extends JavaPlugin {
    private static final Logger LOG = LogManager.getLogger("Blockstates");

    public Launcher(Plugin plugin) {
        super(plugin);

        addListener(PreGeneratorsLoadingEvent.class, event -> PluginElementTypes.load());

        addListener(MCreatorLoadedEvent.class, event -> {
            Workspace workspace = event.getMCreator().getWorkspace();

            workspace.getModElements().stream()
                    .filter(e -> e.getType() == ModElementType.PROCEDURE)
                    .map(e -> (Procedure) e.getGeneratableElement())
                    .forEach(procedure -> {
                        procedure.procedurexml = procedure.procedurexml
                                .replace("\"block_set_blockstate\">",
                                        "\"block_set_integer_property\"><value name=\"property\"><block type=\"text\"><field name=\"TEXT\">blockstate</field></block></value>")
                                .replace("\"block_get_blockstate\">",
                                        "\"blockstate_get_integer_property\"><value name=\"property\"><block type=\"text\"><field name=\"TEXT\">blockstate</field></block></value>")
                                .replace("\"block_with_blockstate\">",
                                        "\"blockstate_with_integer_property\"><value name=\"property\"><block type=\"text\"><field name=\"TEXT\">blockstate</field></block></value>");
                        procedure.getModElement().reinit(workspace);
                        workspace.getGenerator().generateElement(procedure);
                        workspace.getModElementManager().storeModElement(procedure);
                        procedure.finalizeModElementGeneration();
                    });

            List<Blockstates> converters = workspace.getModElements().stream()
                    .filter(e -> e.getType() == PluginElementTypes.BLOCKSTATES)
                    .map(e -> (Blockstates) e.getGeneratableElement())
                    .toList();

            for (Blockstates converter : converters) {
                ModElement blockElement = workspace.getModElementByName(converter.block);
                if (blockElement == null) continue;
                Block block = (Block) blockElement.getGeneratableElement();

                block.customProperties.removeIf(value ->
                        value.property().getPrefixedName("CUSTOM").startsWith("CUSTOM:blockstate"));

                PropertyData<Integer> property = new IntegerType("CUSTOM:blockstate",
                        0, converter.getBlockstateAmount());
                block.customProperties.add(new PropertyDataWithValue<>(property, 0));

                block.states.clear();
                int index = 0;
                for (Blockstates.BlockstateListEntry state : converter.blockstateList) {
                    index++;
                    Block.StateEntry stateEntry = new Block.StateEntry();
                    stateEntry.boundingBoxes = state.getValidBoundingBoxes();
                    stateEntry.hasCustomBoundingBox = !stateEntry.boundingBoxes.isEmpty();
                    stateEntry.customModelName = state.customModelName;
                    stateEntry.renderType = state.renderType;
                    stateEntry.texture = state.texture;
                    stateEntry.textureBack = state.textureBack;
                    stateEntry.textureFront = state.textureFront;
                    stateEntry.textureTop = state.textureTop;
                    stateEntry.textureLeft = state.textureLeft;
                    stateEntry.textureRight = state.textureRight;
                    stateEntry.particleTexture = state.particleTexture;

                    StateMap stateMap = new StateMap();
                    stateMap.put(block.customProperties.getLast().property(), index);
                    stateEntry.stateMap = stateMap;
                    stateEntry.setWorkspace(workspace);
                    block.states.add(stateEntry);
                }

                blockElement.reinit(workspace);
                workspace.getGenerator().generateElement(block);
                workspace.getModElementManager().storeModElement(block);
                block.finalizeModElementGeneration();

                workspace.getModElementManager().removeModElement(converter.getModElement());
                workspace.removeModElement(converter.getModElement());
            }
        });

        LOG.info("Blockstates plugin was loaded");
    }
}
