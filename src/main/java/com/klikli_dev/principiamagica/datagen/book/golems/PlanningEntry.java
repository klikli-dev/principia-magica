// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.datagen.research.PrincipiaResearch;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class PlanningEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "planning";

    public PlanningEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "one step after another");
        this.notebookPage("notebook", "Golems craft what an order is missing, step by step. Without a scribal orrery they follow two steps: the missing ingredients, then the item. Raw ingredients stay in storage, so the Slate Archive holds only crafted intermediates, surplus and waiting results. A workshop needs a linked archive wall and a work mat for this. A linked scribal orrery lets plans go three steps deep; studying the matter lets it carry deeper plans.");
        this.craftingTab("orrery", "Scribal Orrery", "scribal_orrery");
        this.craftingTab("clock", "Water Clock", "water_clock");
        this.stage("planning", s -> s
                .fact(PrincipiaResearch.GOLEM_PLANNING)
                .title("Learn to plan in steps")
                .icon(ItemRegistry.SCRIBAL_ORRERY.get()));
        this.notebookPage("learned", "Your workshops' scribal orreries now plan up to five steps deep. Astrolabe rings placed around an orrery add one depth each, but your research caps how deep an orrery can plan. Water clocks on the floor around the orrery add parallel orders, and a mirrored pair of clocks or rings adds one more of its kind. The workshop remembers this while you are away.");
    }

    @Override
    protected String entryName() {
        return "Planning in Steps";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SCRIBAL_ORRERY.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
