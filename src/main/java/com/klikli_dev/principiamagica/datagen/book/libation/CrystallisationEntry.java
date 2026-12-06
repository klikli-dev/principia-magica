// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.libation;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class CrystallisationEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "crystallisation";

    public CrystallisationEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                Not everything is dissolved. Some things are grown, and a crystal is grown from an exact chain. In the trough, a libation that matches the chain exactly, with a seed in the input, makes its result. The seed is used up, and the Ka of the recipe is taken from the libation.""");

        this.notebookPage("light", """
                Crystallisation needs light, as the drying slab does. At full light it takes 400 ticks, and dimmer light is slower. Without light it waits.
                \\
                \\
                An extra link, a missing link or a different multiplicity is not the same chain, and the trough will not start.""");

        this.scribePage("scribe",
                "The crystal is grown from the exact word. Add one stroke, and the crystal does not come.");
    }

    @Override
    protected String entryName() {
        return "Crystallisation";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(this.modLoc("textures/gui/book/icon/crystallisation.png"));
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
