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

public class StylusColletsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "stylus_collets";

    public StylusColletsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a ring that gathers the beam");
        this.notebookPage("notebook", "The collet sets light cost, cast range, potency and the Moon-Step blink distance. Brass (starter) is the baseline with 100% cost, +0% range or potency and a 12-block blink; Glazed costs 85% light with +25% range and potency and blinks 15 blocks; Lapis costs 70% light with +50% range and potency and blinks 18 blocks.");
        this.craftingTab("recipe", "Brass Collet", "brass_collet");
        this.imbuingTab("recipe_glazed", "Glazed Collet", "imbuing/glazed_collet", ItemRegistry.GLAZED_COLLET.get());
        this.notebookPage("upgrade", "Combine a new collet with a Casting Stylus in a crafting grid to replace its collet; stored light, active mode and equipped lens are kept.");
        this.notebookPage("meridian", "The Lapis Collet is made on the Meridian Dais from a Glazed Collet using Glaze+Silt and Gleam rays with Lapis Lazuli, Brass Ingot and Amethyst Shard (150 Ka per step).");
    }

    @Override
    protected String entryName() {
        return "Stylus Collets";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LAPIS_COLLET.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
