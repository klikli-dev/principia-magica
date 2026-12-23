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

public class FireLiftEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "fire_lift";

    public FireLiftEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "fire that makes water climb");
        this.notebookPage("notebook", "The fire lift pumps libation up a column of risers stacked on it (up to 8 risers served; its tank holds 500 mB): outlets are the sides of the risers. While fueled it moves 25 mB every 10 ticks to the next outlet that accepts it, burning fuel only while a portion actually moves; a redstone signal pauses it. Feed the firebox by right-clicking with any furnace fuel that leaves no crafting remainder (pitch cakes burn longest, 6400 ticks); empty-hand use takes the fuel back out.");
        this.craftingTab("recipe_lift", "Fire Lift", "libation_lift");
        this.craftingTab("recipe_riser", "Riser", "libation_riser");
    }

    @Override
    protected String entryName() {
        return "Fire Lift";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LIBATION_LIFT.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
