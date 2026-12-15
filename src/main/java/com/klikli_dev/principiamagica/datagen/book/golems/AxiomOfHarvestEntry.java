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
        this.notebookPage("notebook", "The golem tends and harvests crops in its workplace: it harvests ripe crops first, then replants, then applies bone meal where enabled, then tills, taking supplies from and depositing into linked storage. Imbue an axiom tablet with the exact Loam, Sap chain (250 Ka) into a wet axiom, then dry it on a drying slab into the axiom.");
        this.imbuingTab("recipe_wet", "Wet Axiom of Harvest", "imbuing/wet_axiom_of_harvest", ItemRegistry.WET_AXIOM_OF_HARVEST.get());
        this.dryingTab("recipe_dry", "Axiom of Harvest", "drying/axiom_of_harvest", ItemRegistry.AXIOM_OF_HARVEST.get());
        this.notebookPage("variants", "Loam, Sap plus one primal once or twice makes a wet axiom variant; drying keeps the extra principle, so the dried axiom carries the same effect (see Axioms).");
        this.notebookPage("silt", "Plus Silt: +2 max health per link, 2 with one and 4 with two.");
        this.imbuingTab("recipe_silt", "Wet Axiom of Harvest", "imbuing/wet_axiom_of_harvest_silt", "imbuing/wet_axiom_of_harvest_silt_2", ItemRegistry.WET_AXIOM_OF_HARVEST.get());
        this.notebookPage("gleam", "Plus Gleam: +10% movement and work speed per link, 20% with two.");
        this.imbuingTab("recipe_gleam", "Wet Axiom of Harvest", "imbuing/wet_axiom_of_harvest_gleam", "imbuing/wet_axiom_of_harvest_gleam_2", ItemRegistry.WET_AXIOM_OF_HARVEST.get());
        this.notebookPage("sap", "Plus Sap: 15% chance per link to duplicate a harvested block's main drop, 30% with two.");
        this.imbuingTab("recipe_sap", "Wet Axiom of Harvest", "imbuing/wet_axiom_of_harvest_sap", "imbuing/wet_axiom_of_harvest_sap_2", ItemRegistry.WET_AXIOM_OF_HARVEST.get());
        this.notebookPage("ash", "Plus Ash: +0.5 blocks interaction reach per link, +1.0 with two.");
        this.imbuingTab("recipe_ash", "Wet Axiom of Harvest", "imbuing/wet_axiom_of_harvest_ash", "imbuing/wet_axiom_of_harvest_ash_2", ItemRegistry.WET_AXIOM_OF_HARVEST.get());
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
