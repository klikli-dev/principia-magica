// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class KaEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "ka";

    public KaEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the breath of life that dwells in water");
        this.notebookPage("notebook", "Ka is the stored quantity of a libation: offerings dissolve into Ka, its volume in mB is Ka divided by the chain's weight, and everything that spends or splits a libation (imbuing, crystallisation, vessel passes) moves or loses Ka. Joining two libations loses no Ka; only vessel operations dissipate it (union 20%, purification 10%, distillation 5% per pass).");
        this.notebookPage("amounts", "An offering is worth Ka by tier: trace 50, common 100, basic 250, refined 500, precious 1000, rare 2000, into plain water. A heavier chain (compounds and exalted principles weigh more) gives less volume for the same Ka.");
    }

    @Override
    protected String entryName() {
        return "Ka";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("ka");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
