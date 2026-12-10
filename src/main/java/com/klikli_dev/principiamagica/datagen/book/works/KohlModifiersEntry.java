// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.works;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class KohlModifiersEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "kohl_modifiers";

    public KohlModifiersEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "each pigment sees its own");
        this.plannedNotebookPage("notebook", "Gleam gives faint night vision, Silt picks out ores, Sap lengthens the gaze");
    }

    @Override
    protected String entryName() {
        return "Kohl Modifiers";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GRAY;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.ptexIcon("kohl");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
