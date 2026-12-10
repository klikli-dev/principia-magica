// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.works;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class UnguentSalveEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "unguent_salve";

    public UnguentSalveEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "balm for the wounded");
        this.notebookPage("notebook", "honeycomb imbued with Unguent makes a salve that heals and draws out poison");
        this.imbuingTab("recipe", "Unguent Salve", "imbuing/unguent_salve", ItemRegistry.UNGUENT_SALVE.get());
        this.stage("salve", s -> s
                .title("A salve for wounds")
                .description("Obtain an unguent salve")
                .obtain(ItemRegistry.UNGUENT_SALVE.get()));
        this.notebookPage("golems", "using a salve on a golem mends all golems nearby");
        this.notebookPage("modifiers", "Sap -> more healing, Silt -> absorption");
    }

    @Override
    protected String entryName() {
        return "Unguent Salve";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.UNGUENT_SALVE.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
