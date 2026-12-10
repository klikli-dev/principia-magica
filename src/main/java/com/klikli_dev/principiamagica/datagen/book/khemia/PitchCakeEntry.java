// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class PitchCakeEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "pitch_cake";

    public PitchCakeEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a fire that will not go out");
        this.plannedNotebookPage("notebook", "a fuel cake of pitch that burns several times longer than coal, also in the Fire Lift");
    }

    @Override
    protected String entryName() {
        return "Pitch Cake";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GRAY;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.ptexIcon("bitumen");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
