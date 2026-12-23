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

public class NatronSpongeEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "natron_sponge";

    public NatronSpongeEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "salt that drinks");
        this.notebookPage("notebook", "A reusable natron sponge: right-click a vessel with it and its whole libation is blotted out and discarded; the sponge is kept. It refuses while a vessel pass is in progress, but still clears raw input and other libations.");
        this.craftingTab("recipe", "Natron Sponge", "natron_sponge");
    }

    @Override
    protected String entryName() {
        return "Natron Sponge";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.NATRON_SPONGE.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
