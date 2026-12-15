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

public class TeachingOstraconEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "teaching_ostracon";

    public TeachingOstraconEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a student's shard");
        this.notebookPage("notebook", "Read a teaching ostracon in hand to record a reading: it teaches the chain of one item you do not know yet (with its whole kin group), leaning toward chains relevant to your open seshta and the site's focus. It is found, not crafted, inside encrusted relics.");
    }

    @Override
    protected String entryName() {
        return "Teaching Ostraca";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.TEACHING_OSTRACON.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
