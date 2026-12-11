package net.nerdypuzzle.blockstates.parts;

import net.mcreator.ui.MCreator;
import net.mcreator.ui.component.entries.JSimpleEntriesList;
import net.mcreator.ui.help.IHelpContext;
import net.mcreator.ui.init.L10N;
import net.mcreator.ui.validation.AggregatedValidationResult;
import net.nerdypuzzle.blockstates.elements.Blockstates;

import javax.swing.*;
import java.util.List;

public class JBlockstateList extends JSimpleEntriesList<JBlockstateListEntry, Blockstates.BlockstateListEntry> {
    public JBlockstateList(MCreator mcreator, IHelpContext gui) {
        super(mcreator, gui);
        add.setText(L10N.t("elementgui.blockstates.add_entry"));
    }

    public AggregatedValidationResult getValidationResult() {
        AggregatedValidationResult result = new AggregatedValidationResult();
        entryList.forEach(result::addValidationElement);
        return result;
    }

    @Override
    protected JBlockstateListEntry newEntry(JPanel parent, List<JBlockstateListEntry> entryList, boolean userAction) {
        return new JBlockstateListEntry(mcreator, gui, parent, entryList, entryList.size() + 1);
    }
}
