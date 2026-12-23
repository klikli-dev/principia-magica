// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class LibationChannelEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "libation_channel";

    public LibationChannelEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "water led along stone");
        this.notebookPage("notebook", "Channels carry libation along connected neighbours, around corners and down steps: each holds a buffer of 4 portions (100 mB) and flows toward its nearest exit, a channel with a receiver directly below, which drains 25 mB every 10 ticks into that receiver. Different chains never mix, and a refused portion stays in the channel. Sneak-use empty-handed seals the side nearest the click (or reconnects it) to cut a connection from both channels.");
        this.craftingTab("recipe", "Libation Channel", "libation_channel");
    }

    @Override
    protected String entryName() {
        return "Libation Channel";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LIBATION_CHANNEL.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
