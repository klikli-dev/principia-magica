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

public class LongPlanningEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "long_planning";

    public LongPlanningEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the long account");
        this.notebookPage("notebook", "Some things take many steps to make, from the raw material to the finished piece. Further study lets a scribal orrery carry such plans. Astrolabe rings placed around an orrery add one plan depth each, and a ring mirrored through the orrery's centre at the same height as another ring adds one more, but the owner's research caps the depth the orrery can use.");
        this.craftingTab("ring", "Astrolabe Ring", "astrolabe_ring");
        this.stage("long_planning", s -> s
                .fact(PrincipiaResearch.GOLEM_LONG_PLANNING)
                .title("Learn long plans")
                .icon(ItemRegistry.ASTROLABE_RING.get()));
        this.notebookPage("learned", "Your workshops' scribal orreries now plan up to eight steps deep. Research caps an orrery's depth at three steps before this study, five after the first and eight after this one.");
    }

    @Override
    protected String entryName() {
        return "Long Plans";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.ASTROLABE_RING.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
