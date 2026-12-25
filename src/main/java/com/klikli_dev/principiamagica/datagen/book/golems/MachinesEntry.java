// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import net.minecraft.world.item.Items;

public class MachinesEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "machines";

    public MachinesEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the hearth that works while the golem waits");
        this.notebookPage("mark", "A golem can work a machine such as a furnace. Mark the machine for its workshop: with a Stylus that has the workshop selected and no golem selected, click the machine block. A plain click links it, and a second plain click unlinks it, as for a container.");
        this.notebookPage("tablet", "Write what the machine makes on a Recipe Tablet. Use the tablet on a machine block to write that machine. The Machine form takes the machine, one to nine inputs with their amounts, the output with its amount, an optional time limit, and an optional tie to one marked machine. A furnace, blast furnace or smoker fills its output by itself. Sneak with the tablet to tie it to that one machine.");
        this.notebookPage("sides", "Each face of a marked machine takes a role: any, input, fuel or output. With the Stylus, sneak-click a face to change its role: any, then input, fuel and output, then any again. This works with the workshop selected and with a golem selected alike. A plain click on the machine still unlinks it. While the Stylus is in hand, each face shows its role: a square for any, a V for input, a diamond for fuel and a caret for output.");
        this.notebookPage("fuel", "A machine that burns needs fuel. Open the Settings tab of the order board and then its Machines list, and open the machine. Hold a fuel on the cursor and click the fuel cell, or drag a fuel from JEI onto it, and that fuel becomes the machine's fuel. Then press + to keep more of it in the machine, or - to keep less. Remove takes the target away, and the fuel the machine holds stays in it. Only the workshop's owner sets the fuel.");
        this.notebookPage("stuck", "A machine is stuck when it gives no new result within its time limit while it is loaded. Its order says Stuck, and so does the machine's view on the board and Jade. Clear batch ends the batch in that machine. The inputs of the batch and the results it still owes go to the player who clears it, and the sides and the fuel target stay. A machine without fuel is not stuck: its batch keeps running, and its order says No fuel until fuel comes.");
        this.notebookPage("libation", "A libation is not written on a tablet. Its principles are supplied by you, not by the golems. A tablet for an imbuing trough writes its input and its output only.");
    }

    @Override
    protected String entryName() {
        return "Machines";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(Items.FURNACE);
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
