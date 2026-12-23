// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class AxiomEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "axioms";

    public AxiomEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the laws that golems keep");
        this.notebookPage("notebook", "Imbue an axiom tablet into a wet axiom with its exact core chain (Harvest: Loam, Sap; Felling: Shard, Sap; Storage: Bitumen, Sap; 250 Ka), dry the wet axiom on a drying slab (400 ticks at full light) into an axiom, then give the axiom to a golem. Drying keeps the wet axiom's extra principles, so a variant wet axiom dries into the same variant axiom.");
        this.notebookPage("silt", "Extra Silt in the chain: endurance, +2 max health per Silt link while the golem holds the axiom.");
        this.notebookPage("gleam", "Extra Gleam: speed, +10% movement speed and +10% work speed per Gleam link.");
        this.notebookPage("sap", "Extra Sap: yield, per harvested block a 15% chance per Sap link to duplicate its main drop, capped at 100%.");
        this.notebookPage("ash", "Extra Ash: reach, +0.5 blocks of interaction reach per Ash link, horizontally and vertically.");
    }

    @Override
    protected String entryName() {
        return "Axioms";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("axioms");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
