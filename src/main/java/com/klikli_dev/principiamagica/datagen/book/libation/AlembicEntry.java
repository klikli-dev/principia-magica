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

public class AlembicEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "alembic";

    public AlembicEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                The alembic distils. Its first link is moved to the end of the chain and settles there, as an offering settles at the end of a join. Then 5 percent dissipates. It needs at least two links, and it takes half the time of a basin's pass.""");

        this.recipeTab("recipe", "Alembic", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("alembic")));

        this.notebookPage("example", """
                Ash · Silt becomes Silt · Ash: the first link is moved to the end, and it takes its share of the Ka with it.
                \\
                \\
                The recipe takes an empty clay phial.""");

        this.scribePage("scribe",
                "The beak is turned so the vapour is caught, and the first is carried to the last. What was first is now behind.");
    }

    @Override
    protected String entryName() {
        return "Alembic";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.ALEMBIC.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
