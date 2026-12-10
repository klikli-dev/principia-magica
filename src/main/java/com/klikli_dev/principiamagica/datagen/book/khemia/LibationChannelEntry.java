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
        this.notebookPage("notebook", "channels carry libation along, around corners and down steps");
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
