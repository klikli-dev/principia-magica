// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class DiscoveringWorksEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "discovering_works";

    public DiscoveringWorksEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a libation laid into an object stays in it");
        this.notebookPage("notebook", "Imbuing lays an exact libation chain into an object in the Imbuing Trough (200 ticks, Ka from the libation): an unfired clay phial imbued with the Kohl chain (250 Ka) becomes kohl makeup, granting Sight for 3 minutes. Any other chain crafts nothing, and longer chains make stronger variants (see Imbued Works).");
        this.imbuingTab("recipe", "Kohl Makeup", "imbuing/kohl_makeup", ItemRegistry.KOHL_MAKEUP.get());
        this.stage("work", s -> s
                .title("An imbued work")
                .obtain(ItemRegistry.KOHL_MAKEUP.get()));
        this.notebookPage("next", "the Imbued Works chapter is now open");
    }

    @Override
    protected String entryName() {
        return "Discovering Imbued Works";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.HEXAGON_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("imbuement");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
