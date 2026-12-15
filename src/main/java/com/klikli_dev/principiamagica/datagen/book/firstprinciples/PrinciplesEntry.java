// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class PrinciplesEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "principles";

    public PrinciplesEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the four primal substances and their quarrels");
        this.notebookPage("primals", "The four primal principles are Silt, Gleam, Sap and Ash (weight 1 each), in opposed pairs: Silt against Gleam, Sap against Ash. Opposed principles refuse to union and sit side by side inertly in a chain.");
        this.notebookPage("compounds", "Two neighbouring primals union into a compound (weight 2) of matching polarity: Silt and Sap to Loam (light) or Mire (dark); Silt and Ash to Shard or Bitumen; Gleam and Sap to Myrrh or Unguent; Gleam and Ash to Glaze or Kohl. Exalted principles (weight 2 or 3) are rarer still and are not produced by unions yet.");
        this.notebookPage("chains", "A chain is an ordered sequence of links, shown separated by dots with the multiplicity as a superscript (two Silt read as Silt squared): its weight is the weighted sum of its links, and a libation's volume is its Ka divided by that weight. Offerings dissolve into chains, vessels and the Sema Table join them, and imbuing matches them exactly.");
    }

    @Override
    protected String entryName() {
        return "Principles";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("principles");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
