// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class TabletShelvesEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "tablet_shelves";

    public TabletShelvesEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the House of Life");
        this.notebookPage("notebook", "A tablet shelf holds recipe tablets for a whole workshop. Right-click it with a recipe tablet to put the tablet in a free slot. Right-click it with an empty hand to take a tablet back. With a Stylus, click the shelf to link it to a workshop as a part, and click it again to unlink it. The Stylus acts for the workshop of the golem it has selected, or else for the workshop it has selected by right-clicking the board with no golem selected.");
        this.notebookPage("order", "The shelf displays the real tablets placed in it. Its tablets are used for orders and for the golems' work alike. Each tablet keeps its own recipe, so three tablets teach three recipes. A shelf that is not loaded is left out until it loads again. Breaking the shelf drops its tablets.");
        this.notebookPage("parts", "Golems can craft what an order is missing, such as the planks for a chest, before the item itself. For this the workshop needs a silo and a work mat. The golems collect the raw items in the silo, craft at the mat, keep the half-made items in the silo, and deliver the result. An order that one golem makes in one step needs neither.");
        this.craftingTab("silo", "Clay Silo", "clay_silo");
        this.craftingTab("mat", "Work Mat", "work_mat");
        this.notebookPage("build", "To build your first one, place a silo, which is two blocks high, and a work mat near the order board. With a Stylus, click the silo and then the mat to link them; a second click unlinks a part. Then order the item. The Craft tab shows what the golems take from storage, what they make first, and what is missing.");
        this.notebookPage("adds", "A silo holds the items of one order at a time, so more or larger silos allow larger plans. A golem crafts every item at a free work mat, and only one golem works at a mat, so more mats let more golems craft at once. With no mat free, a craft in one step happens beside a chest instead. A planning desk allows longer plans, and each desk after the first lets one more such order run at the same time. A marked machine lets plans include its steps.");
        this.notebookPage("trouble", "If you cancel an order, the golems carry the items in the silo back to storage. While storage is full, they stay in the silo. If you unlink a silo, the order stops and its items go back the same way. If a silo breaks, its items drop on the ground, and the rest of that order's items go back to storage.");
    }

    @Override
    protected String entryName() {
        return "Tablet Shelves";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.TABLET_SHELF.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
