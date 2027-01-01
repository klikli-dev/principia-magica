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

public class BrassEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "brass";

    public BrassEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the scribes' metal, yellow as the sun");
        this.notebookPage("notebook", "Copper crystallised in a joined libation becomes brass: a copper ingot seeded in the trough with the exact chain Gleam, Loam, Ash (250 Ka, in the light) yellows into 1 brass ingot. Brass nuggets (9 from an ingot) and a block of brass (9 ingots) craft from it, and craft back.");
        this.crystallisationTab("recipe_crystallised", "Brass Ingot", "crystallisation/brass_ingot", ItemRegistry.BRASS_INGOT.get());
        this.craftingTab("recipe_nugget", "Brass Nugget", "brass_nugget");
        this.craftingTab("recipe_block", "Block of Brass", "brass_block");
        this.stage("brass", s -> s
                .title("The yellowed metal")
                .description("Obtain a brass ingot")
                .obtain(ItemRegistry.BRASS_INGOT.get()));
        this.notebookPage("next", "the Meridian chapter is now open");
    }

    @Override
    protected String entryName() {
        return "Brass";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.BRASS_INGOT.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
