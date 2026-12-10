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
        this.notebookPage("notebook", "a brass gauge set against a vessel lets a comparator read it");
        this.craftingTab("recipe", "Principle Gauge", "principle_gauge");
        this.stage("gauge", s -> s
                .title("Reading the vessel")
                .description("Craft a principle gauge")
                .craft(ItemRegistry.PRINCIPLE_GAUGE.get()));
        this.notebookPage("filter", "with no filter it reads fill level; right-click with a filled clay phial to filter for that phial's first principle — then it reads that principle's share; sneak-use empty-handed to clear; the filter stays on the gauge when it is broken and picked back up");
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
