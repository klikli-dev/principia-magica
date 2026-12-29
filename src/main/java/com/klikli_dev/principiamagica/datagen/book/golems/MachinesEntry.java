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
        this.notebookPage("tablet", "Write what the machine makes on a Recipe Tablet. Use the tablet on a machine block to write that machine. The Machine form takes the machine, one to nine inputs with their amounts, the output with its amount, an optional time limit, off by default, and an optional tie to one marked machine. A furnace, blast furnace or smoker fills its output by itself. Sneak with the tablet to tie it to that one machine.");
        this.notebookPage("sides", "Each face of a marked machine takes a role: any, input or output. With the Stylus, sneak-click a face to change its role: any, then input and output, then any again. This works with the workshop selected and with a golem selected alike. A plain click on the machine still unlinks it. While the Stylus is in hand, each face shows its role: a square for any, a V for input and a caret for output.");
        this.notebookPage("fuel", "Golems never add fuel to machines and never take fuel out. Supply fuel yourself, for example with a hopper on the side. Coal or other fuel in linked chests is treated as an ordinary item and only used when a recipe asks for it as an ingredient.");
        this.notebookPage("waiting", "No limit waits forever; board golems do other work meanwhile. A tablet's time limit counts loaded seconds without a new result. Then finished results are collected, ingredients go to storage and the machine is free. An order is cancelled with a message; stock targets and lone golems retry after 10 seconds. Multi-step crafts ignore it.");
        this.notebookPage("freeing", "On the board, Clear batch frees a machine and gives its items to you. Unmarking or breaking the machine frees it too. Cancelling an order leaves its ingredients inside. A lone golem frees its machine by unlinking, linking another, or setting the amount to 0. Its items stay inside.");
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
