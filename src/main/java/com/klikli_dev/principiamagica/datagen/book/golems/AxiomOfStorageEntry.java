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

public class AxiomOfStorageEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "axiom_of_storage";

    public AxiomOfStorageEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the law of order");
        this.notebookPage("notebook", "The golem sorts items. Link containers with the stylus: a right-click makes the container Intake, the next makes it Sorted, the next Catch-all, the next unlinks it, and a sneak-click removes it. The golem empties each intake container first: every item goes to the nearest sorted container that already holds that kind of item and has room for it, else to a catch-all container with room, else it stays in the intake, and the golem reports it. Intake containers never take items from the golem, except items with nowhere else to go, which return to an intake. The golem then takes items from catch-all containers and moves each one to the nearest sorted container that already holds that kind of item and has room for it. Items with no such home stay where they are. Sorted containers that hold nothing take nothing. The golem leaves what crafting golems keep in stock, and what an order of theirs has reserved. Several storage golems can share one storage: select a golem with the stylus, then sneak-click another storage golem to join it. Sneak-click a member again to leave, keeping the links it had. Imbue an axiom tablet with the exact Bitumen, Sap chain (250 Ka) into a wet axiom, then dry it on a drying slab into the axiom.");
        this.imbuingTab("recipe_wet", "Wet Axiom of Storage", "imbuing/wet_axiom_of_storage", ItemRegistry.WET_AXIOM_OF_STORAGE.get());
        this.dryingTab("recipe_dry", "Axiom of Storage", "drying/axiom_of_storage", ItemRegistry.AXIOM_OF_STORAGE.get());
        this.notebookPage("variants", "Bitumen, Sap plus one primal once or twice makes a wet axiom variant; drying keeps the extra principle, so the dried axiom carries the same effect (see Axioms).");
        this.notebookPage("silt", "Plus Silt: +2 max health per link, 2 with one and 4 with two.");
        this.imbuingTab("recipe_silt", "Wet Axiom of Storage", "imbuing/wet_axiom_of_storage_silt", "imbuing/wet_axiom_of_storage_silt_2", ItemRegistry.WET_AXIOM_OF_STORAGE.get());
        this.notebookPage("gleam", "Plus Gleam: +10% movement and work speed per link, 20% with two.");
        this.imbuingTab("recipe_gleam", "Wet Axiom of Storage", "imbuing/wet_axiom_of_storage_gleam", "imbuing/wet_axiom_of_storage_gleam_2", ItemRegistry.WET_AXIOM_OF_STORAGE.get());
        this.notebookPage("sap", "Plus Sap: the golem carries one more item stack per link, 2 with two. Sap never duplicates items when sorting.");
        this.imbuingTab("recipe_sap", "Wet Axiom of Storage", "imbuing/wet_axiom_of_storage_sap", "imbuing/wet_axiom_of_storage_sap_2", ItemRegistry.WET_AXIOM_OF_STORAGE.get());
        this.notebookPage("ash", "Plus Ash: +0.5 blocks interaction reach per link, +1.0 with two.");
        this.imbuingTab("recipe_ash", "Wet Axiom of Storage", "imbuing/wet_axiom_of_storage_ash", "imbuing/wet_axiom_of_storage_ash_2", ItemRegistry.WET_AXIOM_OF_STORAGE.get());
    }

    @Override
    protected String entryName() {
        return "Axiom of Storage";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.AXIOM_OF_STORAGE.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
