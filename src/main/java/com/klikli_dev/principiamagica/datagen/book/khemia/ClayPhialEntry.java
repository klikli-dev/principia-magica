// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class ClayPhialEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "clay_phial";

    public ClayPhialEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a small vessel for carrying a libation");
        this.notebookPage("notebook", "drawing a libation into a phial and pouring it out again");
        this.craftingTab("recipe", "Unfired Clay Phial", "unfired_clay_phial");
        this.smeltingTab("recipe_smelting", "Clay Phial", "smelting/clay_phial");
        this.campfireTab("recipe_campfire", "Clay Phial", "campfire/clay_phial");
        this.dryingTab("recipe_drying", "Clay Phial", "drying/clay_phial", ItemRegistry.CLAY_PHIAL.get());
    }

    @Override
    protected String entryName() {
        return "Clay Phial";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.CLAY_PHIAL.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
