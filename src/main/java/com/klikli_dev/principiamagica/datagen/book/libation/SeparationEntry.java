// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.libation;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class SeparationEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "separation";

    public SeparationEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                A libation in a vessel can be worked. Each vessel runs one operation once per pass and keeps the result. The vessel decides what the operation is, and these five are the ones I have found.""");

        this.notebookPage("passes", """
                A pass takes 100 ticks, plus one tick for every 10 mB of the libation. A vessel that has finished a pass waits until its contents have drained before it takes more, and nothing is worked twice.
                \\
                \\
                The result stays in the vessel until a spout, a tap or a pipe draws it off.""");

        this.notebookPage("limits", """
                A vessel takes a libation only within the limits of a chain: at most four links, no link above multiplicity three, and up to 2000 mB. A libation beyond them is refused at the door. An operation that would make one is blocked, and the input stays as it was.""");

        this.notebookPage("light", """
                Some vessels are driven by light. They need light 9 or more, and they run faster the brighter it is, at full speed at light 15. Every operation dissipates a share of the Ka it works on: a union loses 20 percent, a purification 10 percent, and a distillation 5 percent.""");

        this.scribePage("scribe",
                "Each vessel does one work and keeps what is left. Nothing is done twice to the same contents.");
    }

    @Override
    protected String entryName() {
        return "Separation";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(this.modLoc("textures/gui/book/icon/separation.png"));
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
