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

public class KohlModifiersEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "kohl_modifiers";

    public KohlModifiersEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "each pigment sees its own");
        this.notebookPage("notebook", "links after the Kohl core are no longer wasted");
        this.imbuingTab("recipe", "Kohl Makeup", "imbuing/kohl_makeup", ItemRegistry.KOHL_MAKEUP.get());
        this.notebookPage("gleam", "night vision while Sight lasts");
        this.notebookPage("sap", "longer gaze reach");
        this.notebookPage("silt", "ore sense — nearby ores glow while Sight lasts");
    }

    @Override
    protected String entryName() {
        return "Kohl Modifiers";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("kohl_modifiers");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
