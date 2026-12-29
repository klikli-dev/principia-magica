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
        this.notebookPage("notebook", "The golem crafts. Give it a Recipe Tablet with the Axiom of Crafting, right-click the golem with the tablet. The tablet's recipe is written with a Stylus in your inventory, or with single items dropped onto its grid from JEI (see Recipe Tablet). Link its chests with the Stylus: Supply chests it takes ingredients from, Deposit chests it puts what it makes into, and Supply and deposit does both. The golem gathers the ingredients into its pouch and makes all the crafts it has the items for at a free work mat, staying seated between crafts, then stores the results in one trip; it stops earlier if its pouch is full. A golem that cannot work says why: the item it is short of, no room, no free work mat, a chest it cannot reach, or a tablet that is blank or no longer has a recipe. A golem holds one tablet, and a new tablet swaps the old one out, returning the pouch first. Connected to an Order Board, every crafting golem shares the board's storage, tablet shelves, and every tablet held by the board's golems.");
        this.imbuingTab("recipe_wet", "Wet Axiom of Crafting", "imbuing/wet_axiom_of_crafting", ItemRegistry.WET_AXIOM_OF_CRAFTING.get());
        this.dryingTab("recipe_dry", "Axiom of Crafting", "drying/axiom_of_crafting", ItemRegistry.AXIOM_OF_CRAFTING.get());
        this.notebookPage("variants", "Glaze, Sap plus one primal once or twice makes a wet axiom variant; drying keeps the extra principle, so the dried axiom carries the same effect (see Axioms). Sap does nothing for crafting yet.");
        this.notebookPage("keep_intro", "Setting up a stocked craft on an Order Board. The example keeps 64 torches across the workshop.");
        this.notebookPage("keep_seal", "1. Place an Order Board, link a chest as Supply and deposit, and connect a crafting golem with the Axiom of Crafting and a Work Mat.");
        this.notebookPage("keep_amount", "2. Give the workshop a torch Recipe Tablet, either on the golem or on a linked Tablet Shelf.");
        this.notebookPage("keep_ingredients", "3. Open the Order Board's Stock tab, click the add button, pick the torch, set the amount to 64, and click Add.");
        this.notebookPage("keep_link", "4. Put coal and sticks into any linked supply chest.");
        this.notebookPage("keep_result", "5. The golem crafts torches until the workshop holds 64 in total across all linked containers, then stops. If coal or sticks run out, its status names the missing item.");
        this.notebookPage("lone_intro", "A crafting golem without an order board can also craft a set amount directly from its Job tab. Give it a Recipe Tablet, link its chests with the Stylus, and link either one Work Mat (for crafting recipes) or one machine such as a furnace (for machine recipes) with the Stylus. Clicking the same block again unlinks it; clicking another replaces it.");
        this.notebookPage("lone_controls", "On the Job tab, set the item amount in steps of the recipe output (0 is idle), or toggle Unlimited to craft as long as ingredients exist. The Job tab also shows a setup checklist whenever something is still missing (recipe tablet, supply chest, output chest, or matching work mat/machine), and clears it once ready. The amount counts down as items reach the chest and stops at 0; the last results are still collected. Changing or removing the tablet, removing the axiom, or joining an order board resets it and releases a machine batch, leaving its items in the machine. Joining a board discards the golem's own chest and workstation links but keeps carried items. Bench recipes require a linked Work Mat. Golems never add fuel: a machine waits until you supply it.");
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
