// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.works;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class ShardToolsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "shard_tools";

    public ShardToolsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "iron made keen by the water");
        this.plannedNotebookPage("notebook", "iron tools imbued with a Shard libation, with extra effects for speed, durability and drops");
    }

    @Override
    protected String entryName() {
        return "Shard Tools";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GRAY;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.ptexIcon("shard");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
