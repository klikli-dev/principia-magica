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
        this.notebookPage("parts", "Golems can craft what an order is missing, such as planks for a chest, before the item itself. For this a workshop needs a Slate Archive wall and a work mat. Raw ingredients stay in storage and golems fetch them into their pouches as needed. The archive holds crafted intermediates, surplus and waiting results, while golems craft at the mat and deliver the finished item. One-step orders need neither.");
        this.craftingTab("archive", "Archive Slate", "archive_slate");
        this.craftingTab("mat", "Work Mat", "work_mat");
        this.notebookPage("build", "Build a filled rectangle of at least two by two archive blocks, with exactly one Archive Index and up to five wide and four high, all facing the same way. The frame appears when it forms. Link the wall with a Stylus by clicking its index or any block of the formed wall. Place a work mat and link it too, then order the item.");
        this.notebookPage("adds", "The claiming unit is the slate: an order claims the slates it needs, and several orders share one wall, each owning its own slates. The slates an order owns in one wall act as one vessel. A larger wall holds larger plans, and more walls linked to one board hold more at once. A golem crafts at a free work mat, one golem per mat.");
        this.notebookPage("orrery", "A linked scribal orrery lets orders run in parallel and plans go deeper. On its own it gives one parallel order and a plan depth of three. Each water clock on the floor within four blocks horizontally and from one below to four above adds one parallel order, counting at most eight clocks. Each astrolabe ring in that range adds one plan depth. The strongest linked orrery counts, never their sum, and more golems never change these numbers. A marked machine lets plans include its steps.");
        this.notebookPage("symmetry", "A water clock or ring at the same height point-mirrored through the orrery's vertical axis forms a mirrored pair with the one opposite and adds one more of its kind. Symmetry is only a bonus. Research caps the depth at three, five or eight steps. Losing an orrery, clock or ring never cancels running orders; it only prevents new ones from starting.");
        this.notebookPage("trouble", "Cancelling an order makes the golems carry its items from the archive back to storage; while storage is full they stay in their slates. Unlinking the index, losing a wall or breaking a claimed slate ends the order, and its remaining items return to storage. A broken slate drops only its own contents on the ground.");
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
