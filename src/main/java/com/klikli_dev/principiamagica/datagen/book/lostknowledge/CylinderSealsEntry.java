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

public class CylinderSealsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "cylinder_seals";

    public CylinderSealsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the seal that asks a question");
        this.notebookPage("notebook", "a seal asks one gap a yes or no question about family or polarity");
    }

    @Override
    protected String entryName() {
        return "Cylinder Seals";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.CYLINDER_SEAL.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
