// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.khemia;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class FermentingVatEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "fermenting_vat";

    public FermentingVatEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "what sours turns against itself");
        this.notebookPage("notebook", "The Fermenting Vat (T2: 6 links, x5 multiplicity, 8000 mB) turns the first link of a chain into its opposite without extra offerings. Fermentation is restless: while active and for 30 seconds after finishing, it releases Isfet that agitates nearby Meridian Daises.");
        this.notebookPage("forge", "Forged on the Meridian Dais from a Steeping Jar using Bitumen and Unguent rays with Pitch Cake, Brass Ingot and Copper Ingot.");
    }

    @Override
    protected String entryName() {
        return "Fermenting Vat";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.FERMENTING_VAT.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
