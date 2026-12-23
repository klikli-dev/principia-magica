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

public class NatronPelletsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "natron_pellets";

    public NatronPelletsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "salt pressed for the road");
        this.notebookPage("notebook", "Two natron and a sugar press into 3 natron pellets. Eating one (always edible, quick to eat, no nutrition) washes out every harmful mob effect on you and leaves beneficial and neutral ones untouched; knowing the Natron seshta is required first (see the entry condition).");
        this.craftingTab("recipe", "Natron Pellets", "natron_pellets");
    }

    @Override
    protected String entryName() {
        return "Natron Pellets";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.NATRON_PELLETS.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
