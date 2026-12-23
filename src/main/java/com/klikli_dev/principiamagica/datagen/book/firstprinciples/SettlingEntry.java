// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class SettlingEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "settling";

    public SettlingEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "what is left alone sinks and stills");
        this.notebookPage("notebook", "How libations settle over time: when a libation joins another, the addition arrives at the end of the base, and if the meeting links are the same principle their multiplicities stack; adjacent links of one principle always merge into one. No Ka is lost by joining, and an unsettled offering (rotten flesh, Sap then Ash) settles its own links the same way when it dissolves.");
        this.notebookPage("opposed", "Opposed principles do not annul: they sit side by side in the chain and keep their Ka, inert at this tier, though a vessel union refuses them. Only a vessel's operation dissipates Ka, never settling itself.");
    }

    @Override
    protected String entryName() {
        return "Settling";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("settling");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
