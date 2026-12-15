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
        this.notebookPage("notebook", "The golem fells and replants trees in its workplace: it fells natural trees with an axe from linked storage (only trees whose leaves can still decay, so player-placed wood is untouched), replants a sapling on each stump, and picks up fallen saplings and sticks in the zone. Imbue an axiom tablet with the exact Shard, Sap chain (250 Ka) into a wet axiom, then dry it on a drying slab into the axiom.");
        this.imbuingTab("recipe_wet", "Wet Axiom of Felling", "imbuing/wet_axiom_of_felling", ItemRegistry.WET_AXIOM_OF_FELLING.get());
        this.dryingTab("recipe_dry", "Axiom of Felling", "drying/axiom_of_felling", ItemRegistry.AXIOM_OF_FELLING.get());
        this.notebookPage("variants", "Shard, Sap plus one primal once or twice makes a wet axiom variant; drying keeps the extra principle, so the dried axiom carries the same effect (see Axioms).");
        this.notebookPage("silt", "Plus Silt: +2 max health per link, 2 with one and 4 with two.");
        this.imbuingTab("recipe_silt", "Wet Axiom of Felling", "imbuing/wet_axiom_of_felling_silt", "imbuing/wet_axiom_of_felling_silt_2", ItemRegistry.WET_AXIOM_OF_FELLING.get());
        this.notebookPage("gleam", "Plus Gleam: +10% movement and work speed per link, 20% with two.");
        this.imbuingTab("recipe_gleam", "Wet Axiom of Felling", "imbuing/wet_axiom_of_felling_gleam", "imbuing/wet_axiom_of_felling_gleam_2", ItemRegistry.WET_AXIOM_OF_FELLING.get());
        this.notebookPage("sap", "Plus Sap: 15% chance per link to duplicate a felled block's main drop, 30% with two.");
        this.imbuingTab("recipe_sap", "Wet Axiom of Felling", "imbuing/wet_axiom_of_felling_sap", "imbuing/wet_axiom_of_felling_sap_2", ItemRegistry.WET_AXIOM_OF_FELLING.get());
        this.notebookPage("ash", "Plus Ash: +0.5 blocks interaction reach per link, +1.0 with two.");
        this.imbuingTab("recipe_ash", "Wet Axiom of Felling", "imbuing/wet_axiom_of_felling_ash", "imbuing/wet_axiom_of_felling_ash_2", ItemRegistry.WET_AXIOM_OF_FELLING.get());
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
