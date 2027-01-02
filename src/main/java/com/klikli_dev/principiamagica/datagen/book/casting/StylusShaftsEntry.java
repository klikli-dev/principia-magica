// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.casting;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class StylusShaftsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "stylus_shafts";

    public StylusShaftsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a reed that holds the heavens");
        this.notebookPage("notebook", "The shaft sets the Solar and Lunar light caps and how fast open sky refills them. The starter Copper Shaft holds 600 of each; Sun-Inlaid Brass holds 3,000 Solar and 1,200 Lunar with double daytime sky gain; Moon-Inlaid Brass holds 1,200 Solar and 3,000 Lunar with double nighttime gain; Alabaster holds 6,000 of each with triple day and night sky gain.");
        this.imbuingTab("recipe_sun", "Sun-Inlaid Brass Shaft", "imbuing/sun_inlaid_brass_shaft", ItemRegistry.SUN_INLAID_BRASS_SHAFT.get());
        this.imbuingTab("recipe_moon", "Moon-Inlaid Brass Shaft", "imbuing/moon_inlaid_brass_shaft", ItemRegistry.MOON_INLAID_BRASS_SHAFT.get());
        this.notebookPage("upgrade", "Combine a new shaft with a Casting Stylus in a crafting grid to replace its shaft; stored light, active mode and equipped lens are kept, with each tank clamped to the new cap.");
        this.notebookPage("meridian", "The Alabaster Shaft is made on the Meridian Dais from a Sun-Inlaid or Moon-Inlaid Brass Shaft using Silt+Gleam and Kohl rays with Quartz, Gold Ingot and Glowstone Dust (150 Ka per step).");
    }

    @Override
    protected String entryName() {
        return "Stylus Shafts";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.ALABASTER_SHAFT.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
