// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookCraftingRecipePageModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class AxiomTabletEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "axiom_tablet";

    public AxiomTabletEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        // TODO requires first_principles/the_stylus: the Axiom Tablet recipe below takes the copper stylus.
        this.notebookPage("notebook", """
                A blank tablet, pressed from quickened clay with a stylus. The scribe treats wet clay as something that *listens*. Once a law is written into it, the tablet is an axiom in waiting.""");

        this.recipeTab("recipe", "Axiom Tablet", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("axiom_tablet")));

        this.stage("axiom_tablet", s -> s
                .title("An axiom tablet")
                .craft(ItemRegistry.AXIOM_TABLET.get()));

        this.scribePage("scribe",
                "Wet clay is open. It takes the word and the thumbprint and the fly that lands on it. Do not let it hear what you do not mean.");
    }

    @Override
    protected String entryName() {
        return "Axiom Tablet";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.AXIOM_TABLET.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
