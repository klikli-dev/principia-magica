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

public class PrincipleGaugeEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "principle_gauge";

    public PrincipleGaugeEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a needle that reads the water");
        this.notebookPage("notebook", "A brass gauge set against the side of any libation vessel lets a comparator read the vessel: with no filter it reads the fill level (0 to 15 by volume). Place it facing the vessel it should read.");
        this.craftingTab("recipe", "Principle Gauge", "principle_gauge");
        this.stage("gauge", s -> s
                .title("Reading the vessel")
                .description("Craft a principle gauge")
                .craft(ItemRegistry.PRINCIPLE_GAUGE.get()));
        this.notebookPage("filter", "Right-click the gauge with a filled clay phial to filter it for that phial's first principle: the signal is then 0 if the vessel's chain holds no link of exactly that principle, else 1 + 14 times that link's share of the chain weight. Sneak-use empty-handed to clear the filter; a plain empty-hand click shows the filter in the action bar. The filter stays on the gauge when it is broken and picked back up.");
    }

    @Override
    protected String entryName() {
        return "Principle Gauge";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.PRINCIPLE_GAUGE.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
