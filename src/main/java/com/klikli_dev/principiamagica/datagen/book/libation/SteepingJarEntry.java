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

public class SteepingJarEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "steeping_jar";

    public SteepingJarEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                The steeping jar is the union in darkness. It joins the dark compounds, Mire, Bitumen, Unguent and Kohl, with the same 20 percent dissipation as the basin. It does not need light, but it takes twice as long, and its lid is closed while it works.""");

        this.recipeTab("recipe", "Steeping Jar", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("steeping_jar")));

        this.notebookPage("example", """
                Silt² · Ash becomes Silt · Bitumen in darkness. The Silt and the Ash at the join unite into Bitumen, and the Silt that was in front stays.""");

        this.scribePage("scribe",
                "The jar is covered and the dark works upon what is inside. What is joined there is joined for good.");
    }

    @Override
    protected String entryName() {
        return "Steeping Jar";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.STEEPING_JAR.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
