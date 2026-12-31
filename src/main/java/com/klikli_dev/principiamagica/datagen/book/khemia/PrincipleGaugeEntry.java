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
        this.notebookPage("filter", "Right-click the gauge empty-handed to pick a principle or build a chain in order, or right-click with a filled clay phial to copy its chain. With a single principle, the signal is 0 if absent else 1 + 14 times its share of the chain weight. With a multi-link chain, the signal is 15 when the vessel holds that exact chain and 0 otherwise. Sneak-use empty-handed (or press Clear) to read the vessel's fill level regardless of the principles in it. You can also sneak-use a gauge in hand to configure it before placing, and a broken gauge keeps its filter.");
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
