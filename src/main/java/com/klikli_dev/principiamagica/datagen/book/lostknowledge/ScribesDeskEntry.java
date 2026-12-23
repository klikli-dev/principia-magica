// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class ScribesDeskEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "scribes_desk";

    public ScribesDeskEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the desk where the unfinished is finished");
        this.notebookPage("notebook", "The Scribe's Desk has a papyrus slot, an offering slot and a seal slot. Place an unbound seshta papyrus in it and work on its gaps: every action is decided by what the offering slot holds.");
        this.craftingTab("recipe", "Scribe's Desk", "scribes_desk");
        this.notebookPage("papyrus", "Placing a papyrus shows its known principles, its open gaps and the readings that fit it. Select a gap first: sacrifices and pours probe only that gap, and a reading fills only the one place it fits that covers that gap.");
        this.notebookPage("actions", "Sacrifice an item to probe the selected gap and consume it (profane items and repeat probes are refused, nothing consumed); pour a filled clay phial or a formula ostracon to fill what its chain fits at the selected gap, or probe it otherwise; spend a known reading to fill its fitting place for good. A cylinder seal in the seal slot probes every open gap at once instead.");
    }

    @Override
    protected String entryName() {
        return "Scribe's Desk";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.STAR_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SCRIBES_DESK.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
