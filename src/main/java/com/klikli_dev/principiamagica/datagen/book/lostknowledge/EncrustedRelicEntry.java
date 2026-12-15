// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class EncrustedRelicEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "encrusted_relic";

    public EncrustedRelicEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "finds still wrapped in their crust");
        this.notebookPage("notebook", "Brushes draw encrusted relics from suspicious sand and gravel: a find still wrapped in its crust, holding a hidden payload. Dry it on a drying slab (1200 ticks at full light, three times a normal drying) to unwrap what it holds: a teaching ostracon, a formula ostracon, a cylinder seal, or a seshta tablet.");
        this.dryingTab("recipe", "Encrusted Relic", "drying/encrusted_relic", ItemRegistry.ENCRUSTED_RELIC.get());
    }

    @Override
    protected String entryName() {
        return "Encrusted Relics";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.ENCRUSTED_RELIC.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
