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

public class ScribesBrushEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "scribes_brush";

    public ScribesBrushEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                The old brush lifts the dust a little at a time, and a tablet takes the better part of a hundred ticks under it. A brass head with a feather tuft strokes three times as quickly. The old brush still works, only slower.""");

        this.recipeTab("recipe", "Scribe's Brush", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("scribes_brush")));

        this.scribePage("scribe",
                "The dust is lifted, not scraped. The clay keeps what it holds, and the hand that holds the brush is quicker for it.");
    }

    @Override
    protected String entryName() {
        return "Scribe's Brush";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SCRIBES_BRUSH.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
