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

public class ImbuingTroughEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "imbuing_trough";

    public ImbuingTroughEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "pouring a libation over a thing");
        this.notebookPage("notebook", "A two-block-tall basin with an elevated brass cradle and an overhead pouring arch. Pour a libation into either half (it holds one chain within the usual vessel limits) and place one item on the cradle: the arch pours a continuous veil of libation over it and imbues it in 200 ticks only if the chain matches its recipe exactly. Crystallisation also runs here (see Crystallisation).");
        this.notebookPage("kiln", "A lit Kiln Lamp (a Glazed Lamp with Ash) within 4 blocks speeds up both the imbuing and the crystallisation by 25% per Ash, up to twice as fast. Crystallisation still needs light.");
        this.craftingTab("recipe", "Imbuing Trough", "imbuing_trough");
        this.notebookPage("cost", "Each imbuing spends Ka from the libation: a fixed price per item (50 to 250 Ka for the base works, scaled up with the weight of longer variant chains), or 50 Ka per restored charge for the seeking scarab. The result waits in the output slot until it is taken.");
    }

    @Override
    protected String entryName() {
        return "Imbuing Trough";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.IMBUING_TROUGH.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
