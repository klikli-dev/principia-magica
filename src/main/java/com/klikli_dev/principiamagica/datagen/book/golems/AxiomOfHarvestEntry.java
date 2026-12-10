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

public class AxiomOfHarvestEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "axiom_of_harvest";

    public AxiomOfHarvestEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the law of reaping");
        this.notebookPage("notebook", "the golem tends and harvests crops");
        this.imbuingTab("recipe_wet", "Wet Axiom of Harvest", "imbuing/wet_axiom_of_harvest", ItemRegistry.WET_AXIOM_OF_HARVEST.get());
        this.dryingTab("recipe_dry", "Axiom of Harvest", "drying/axiom_of_harvest", ItemRegistry.AXIOM_OF_HARVEST.get());
    }

    @Override
    protected String entryName() {
        return "Axiom of Harvest";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.AXIOM_OF_HARVEST.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
