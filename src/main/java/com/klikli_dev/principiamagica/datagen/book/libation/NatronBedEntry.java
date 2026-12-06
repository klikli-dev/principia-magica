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

public class NatronBedEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "natron_bed";

    public NatronBedEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                The Natron Bed purifies. It takes the last principle of the chain, one unit of it, and sets it aside as a byproduct. The byproduct goes into the Dregs Jar set directly below the bed, and without a jar it is lost. Then 10 percent of the Ka dissipates.""");

        this.recipeTab("recipe", "Natron Bed", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("natron_bed")));

        this.notebookPage("example", """
                Silt · Ash² becomes Silt · Ash in the bed, with a byproduct of Ash. The main chain may not become empty, so a single unit of one principle cannot be purified.""");

        this.recipeTab("recipe_dregs", "Dregs Jar", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("dregs_jar")));

        this.notebookPage("dregs", """
                The Dregs Jar holds the byproduct and runs no operation. It takes identical chains only, up to 2000 mB, and what does not fit is lost.""");

        this.scribePage("scribe",
                "Take the last of the powers and set it aside in the jar below. What is not set aside is lost.");
    }

    @Override
    protected String entryName() {
        return "Natron Bed";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.NATRON_BED.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
