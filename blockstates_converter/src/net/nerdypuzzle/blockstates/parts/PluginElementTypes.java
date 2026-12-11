package net.nerdypuzzle.blockstates.parts;

import net.mcreator.element.ModElementType;
import net.mcreator.generator.GeneratorFlavor;
import net.nerdypuzzle.blockstates.elements.Blockstates;
import net.nerdypuzzle.blockstates.elements.BlockstatesGUI;

import static net.mcreator.element.ModElementTypeLoader.register;
import static net.mcreator.generator.GeneratorFlavor.BaseLanguage.JAVA;

public class PluginElementTypes {
    public static ModElementType<?> BLOCKSTATES;

    public static void load() {
        BLOCKSTATES = register(
                new ModElementType<>("blockstates", 'B', BlockstatesGUI::new, Blockstates.class)
        ).coveredOn(GeneratorFlavor.baseLanguage(JAVA));
    }
}
