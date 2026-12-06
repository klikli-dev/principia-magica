// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.libation;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookCraftingRecipePageModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class BrassEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "brass";

    public BrassEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                Brass is copper that has yellowed, the xanthosis the old makers wrote about. I know no other metal that yellows copper, so I make brass in the trough instead. One copper ingot, crystallised with Gleam · Loam · Ash in the light for 250 Ka, makes one brass ingot.""");

        this.recipeTab("recipe_nugget", "Brass Nugget", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("brass_nugget")));

        this.recipeTab("recipe_block", "Block of Brass", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("brass_block")));

        this.notebookPage("nuggets", """
                A brass ingot gives nine nuggets, and nine nuggets make an ingot again. Nine ingots make a block, and a block gives back nine ingots.""");

        this.scribePage("scribe",
                "The copper was left in the sun until it yellowed, and the yellow was counted as a metal of its own.");
    }

    @Override
    protected String entryName() {
        return "Brass";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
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
