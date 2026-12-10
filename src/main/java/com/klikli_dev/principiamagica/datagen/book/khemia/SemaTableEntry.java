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

public class SemaTableEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "sema_table";

    public SemaTableEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the binding of the two lands");
        this.notebookPage("notebook", "joining two libations: the lotus vase holds the base, the papyrus vase the addition");
        this.craftingTab("recipe_sema", "Sema Table", "sema_table");
        this.craftingTab("recipe_lotus", "Lotus Vase", "lotus_vase");
        this.craftingTab("recipe_papyrus", "Papyrus Vase", "papyrus_vase");
    }

    @Override
    protected String entryName() {
        return "Sema Table";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SEMA_TABLE.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
