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

public class SandalsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "sandals";

    public SandalsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the messenger's sandals");
        this.notebookPage("notebook", "leather boots imbued with Sap become sandals that quicken the step");
        this.imbuingTab("recipe", "Sandals", "imbuing/sandals", ItemRegistry.SANDALS.get());
        this.stage("sandals", s -> s
                .title("Light feet")
                .description("Obtain sandals")
                .obtain(ItemRegistry.SANDALS.get()));
        this.notebookPage("modifiers", "Sap -> speed, Gleam -> step up, Silt -> softer landings");
    }

    @Override
    protected String entryName() {
        return "Sandals";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SANDALS.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
