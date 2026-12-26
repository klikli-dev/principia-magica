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
        this.notebookPage("order", "The shelf's tablets are used for orders and for the golems' work alike. Each tablet keeps its own recipe, so three tablets teach three recipes. A shelf that is not loaded is left out until it loads again. Breaking the shelf drops its tablets.");
        this.notebookPage("parts", "The workshop's other parts link the same way as a shelf: a silo holds the workshop's stock, two blocks high, and clicking either half links it. A work mat is the place where one golem works, and a planning desk is a low desk for the plans; neither does anything yet. The Stylus links and unlinks them like a shelf.");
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
