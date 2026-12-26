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
        this.notebookPage("notebook", "The golem crafts. Give it a Recipe Tablet with the Axiom of Crafting, right-click the golem with the tablet. The tablet's recipe is written with a Stylus in your inventory, or with single items dropped onto its grid from JEI (see Recipe Tablet). Link its chests with the Stylus: Supply chests it takes ingredients from, Deposit chests it puts what it makes into, and Supply and deposit does both. The golem gathers the ingredients into its pouch and crafts one item at a time, at a free work mat of its workshop, else beside the chest it fills. A golem that is stuck says why: the item it is short of, no room, a chest it cannot reach, or a tablet that is blank or no longer has a recipe. A golem holds one recipe, and a new tablet swaps the old one out, returning the pouch first. Crafting golems can share their chests with each other, not with storage golems.");
        this.imbuingTab("recipe_wet", "Wet Axiom of Crafting", "imbuing/wet_axiom_of_crafting", ItemRegistry.WET_AXIOM_OF_CRAFTING.get());
        this.dryingTab("recipe_dry", "Axiom of Crafting", "drying/axiom_of_crafting", ItemRegistry.AXIOM_OF_CRAFTING.get());
        this.notebookPage("variants", "Glaze, Sap plus one primal once or twice makes a wet axiom variant; drying keeps the extra principle, so the dried axiom carries the same effect (see Axioms). Sap does nothing for crafting yet.");
        this.notebookPage("keep_intro", "Setting up a stocked craft, in this order. The example keeps 64 torches in a chest.");
        this.notebookPage("keep_seal", "1. Give a golem the Axiom of Crafting in its axiom slot. Write a torch on a Recipe Tablet and give it to the golem. Put a Clay Seal on the side of a chest, and set its Items to allow a torch.");
        this.notebookPage("keep_amount", "2. Select the golem with a Stylus, and click that chest until its role reads Deposit, so the golem puts the torches there.");
        this.notebookPage("keep_ingredients", "3. Right-click the torch entry in the seal's Items grid, so its amount row shows, and type 64 or scroll to it. Hold Shift to scroll in bigger steps. The entry shows the amount. The row only shows once a crafting golem deposits into the chest, and never on a deny list: the info icon on the seal's screen says why.");
        this.notebookPage("keep_link", "4. Put coal and sticks into a second chest. Link it to the golem with the Stylus, and click it until its role reads Supply.");
        this.notebookPage("keep_result", "5. The golem crafts torches until the chest holds 64, and then stops. It never takes the last 64 torches from the chest, so the stocked torches are kept. If the golem is short of coal or sticks, its status names the missing item.");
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
