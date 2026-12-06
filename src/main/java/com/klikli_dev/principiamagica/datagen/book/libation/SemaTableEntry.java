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

public class SemaTableEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "sema_table";

    public SemaTableEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        // TODO requires first_principles/settling: the Sema Table joins its vases by the rules of settling.
        this.notebookPage("notebook", """
                The sema is the sign of the Two Lands, lotus and papyrus bound around one stem. The table joins a base and an addition into one chain. The lotus vase beside it holds the base, and the papyrus vase holds the addition. Each takes exactly one.""");

        this.recipeTab("recipe_sema", "Sema Table", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("sema_table")));

        this.recipeTab("recipe_lotus", "Lotus Vase", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("lotus_vase")));

        this.recipeTab("recipe_papyrus", "Papyrus Vase", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("papyrus_vase")));

        this.notebookPage("cycle", """
                Every 40 ticks the table takes one measure, 100 mB, from each vase and joins them. The result goes into its output, which spouts, taps and pipes drain. The output holds 500 mB.
                \\
                \\
                Opposed principles sit side by side in the output. A redstone signal pauses the cycle. The comparator shows how many cycles are ready.""");

        this.scribePage("scribe",
                "Let the upper come first, and the two shall be one land.");
    }

    @Override
    protected String entryName() {
        return "Sema Table";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SEMA_TABLE.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
