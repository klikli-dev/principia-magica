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
        this.notebookPage("notebook", "A clay phial carries 250 mB of one libation and stacks to 16 when empty or identically filled. Right-click a slab, trough or vessel to fill from it or pour into it; sneak-right-click tops the phial up from the container.");
        this.craftingTab("recipe", "Unfired Clay Phial", "unfired_clay_phial");
        this.recipesTab("recipe_firing", "Firing the Clay Phial", ItemRegistry.CLAY_PHIAL.get(),
                "smelting/clay_phial", "campfire/clay_phial", "drying/clay_phial");
        this.notebookPage("firing", "Craft unfired phials from clay balls, then fire one: smelt it, campfire-cook it, or dry it on a drying slab in the light; all three give the same phial.");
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
