// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class SightEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "sight";

    public SightEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        // TODO requires libation/steeping_jar: kohl is a dark compound, so the sight waits on the steeping jar. It will also gain
        // research child entries and Libation progress. There is no kohl item yet, so this entry is text only.
        this.notebookPage("notebook", """
                I have been trying to read the principles in things by looking alone, and I cannot. The eye is not made for it. The old scribe wrote that the eye needs help, and named the help: kohl.""");

        this.notebookPage("kohl", """
                **Kohl** is the means of sight. Anoint the eyes with it and they open. While the kohl lasts, I see the principles within things.
                \\
                \\
                Without it, an offering is made blind. The principles stay hidden, and the most I can read is "Unknown Principle".""");

        this.notebookPage("kohl_compound", """
                Kohl is a dark compound, a union of Gleam and Ash made in darkness.""");

        this.scribePage("scribe",
                "Let the eyes be painted with the black of the far lands, and the hidden things shall be seen. Who goes forth without it goes forth blind.");
    }

    @Override
    protected String entryName() {
        return "Sight";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(this.modLoc("textures/gui/book/icon/sight.png"));
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
