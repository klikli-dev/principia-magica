// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.datagen.research.PrincipiaResearch;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class NatronEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "natron";

    public NatronEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the salt of purification");
        this.notebookPage("notebook", "what natron is and why its making is hidden");
        this.seshtaStages("Natron", PrincipiaResearch.SESHTA_NATRON);
        this.notebookPage("making", "sand crystallises into natron in the right libation");
        this.crystallisationTab("recipe", "Natron", "crystallisation/natron", ItemRegistry.NATRON.get());
        this.notebookPage("uses", "where natron is used");
    }

    @Override
    protected String entryName() {
        return "Natron";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.NATRON.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
