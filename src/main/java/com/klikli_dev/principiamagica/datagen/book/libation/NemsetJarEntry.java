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

public class NemsetJarEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "nemset_jar";

    public NemsetJarEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                The Nemset Jar is a pool. It holds one identical chain, up to 2000 mB, and the Ka of what is poured in adds up. It runs no operation, so it is where a libation waits to be drawn off, and the comparator shows how full it is.""");

        this.recipeTab("recipe", "Nemset Jar", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("nemset_jar")));

        this.notebookPage("drain", """
                Spouts, taps and pipes drain the jar, as they drain any vessel. Only the identical chain can be poured into it, so one jar never holds two libations.""");

        this.scribePage("scribe",
                "The jar of water is set into the ground of the house, and the house is never without it.");
    }

    @Override
    protected String entryName() {
        return "Nemset Jar";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.NEMSET_JAR.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
