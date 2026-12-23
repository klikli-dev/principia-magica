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
        this.notebookPage("notebook", "A tablet shelf keeps recipe tablets for a whole workshop, the House of Life. Its tablets teach every golem of the workshop: a golem crafts what a shelf's tablet makes when its own tablet does not. Put a recipe tablet on a free slot of the shelf with a right-click. Hold a Stylus and click the shelf to link it to the workshop, as the golems are linked, so the workshop knows its tablets.");
        this.notebookPage("order", "The shelf's tablets are used for orders and for the golems' work alike. Each recipe tablet keeps its own recipe, so a shelf with three tablets teaches three recipes. A shelf in an area that is not loaded is left out until it loads again. Breaking the shelf drops its tablets, as a coffer drops its contents.");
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
