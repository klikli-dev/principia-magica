// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class AxiomOfFellingEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "axiom_of_felling";

    public AxiomOfFellingEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the law of the axe");
        this.notebookPage("notebook", "the golem fells and replants trees");
        this.imbuingTab("recipe_wet", "Wet Axiom of Felling", "imbuing/wet_axiom_of_felling", ItemRegistry.WET_AXIOM_OF_FELLING.get());
        this.dryingTab("recipe_dry", "Axiom of Felling", "drying/axiom_of_felling", ItemRegistry.AXIOM_OF_FELLING.get());
    }

    @Override
    protected String entryName() {
        return "Axiom of Felling";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.AXIOM_OF_FELLING.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
