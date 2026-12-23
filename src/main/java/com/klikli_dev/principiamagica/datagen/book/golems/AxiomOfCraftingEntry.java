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

public class AxiomOfCraftingEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "axiom_of_crafting";

    public AxiomOfCraftingEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the law of making");
        this.notebookPage("notebook", "The golem crafts. Give it a Recipe Tablet with the Axiom of Crafting, right-click the golem with the tablet. Write the recipe on the tablet with a Stylus in your inventory, or drag single items onto its grid from JEI. The golem gathers the ingredients from its linked containers into its pouch, sits down near a container and crafts one item at a time. It delivers the results to the container whose seal keeps that item in stock. Keep items in stock with a Clay Seal: set the item in its Items list and set the amount to keep. The golem only takes what is above that amount from a container, so a stocked item is never used up. A golem that is stuck says why: a missing ingredient, no room, a container it cannot reach, or a tablet that is blank or no longer has a recipe. A golem holds one recipe, and a new tablet swaps the old one out, returning the pouch first. Several golems can share one storage with a stylus, as storage golems do.");
        this.imbuingTab("recipe_wet", "Wet Axiom of Crafting", "imbuing/wet_axiom_of_crafting", ItemRegistry.WET_AXIOM_OF_CRAFTING.get());
        this.dryingTab("recipe_dry", "Axiom of Crafting", "drying/axiom_of_crafting", ItemRegistry.AXIOM_OF_CRAFTING.get());
        this.notebookPage("variants", "Glaze, Sap plus one primal once or twice makes a wet axiom variant; drying keeps the extra principle, so the dried axiom carries the same effect (see Axioms). Sap does nothing for crafting yet.");
    }

    @Override
    protected String entryName() {
        return "Axiom of Crafting";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.AXIOM_OF_CRAFTING.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
