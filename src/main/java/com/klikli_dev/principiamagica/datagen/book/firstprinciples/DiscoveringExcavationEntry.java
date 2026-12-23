// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class DiscoveringExcavationEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "discovering_excavation";

    public DiscoveringExcavationEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the sands keep what the scribes lost");
        this.notebookPage("notebook", "Old sites hold encrusted relics in suspicious sand and gravel, and Sight shows glints above them through up to 2 blocks of cover: brush the block to draw the find, then dry the relic on a drying slab to reveal it (see Lost Knowledge).");
        this.stage("relic", s -> s
                .title("A relic from the sand")
                .obtain(ItemRegistry.ENCRUSTED_RELIC.get()));
        this.notebookPage("next", "the Lost Knowledge chapter is now open");
    }

    @Override
    protected String entryName() {
        return "Discovering Excavation";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.HEXAGON_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SCRIBES_BRUSH.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
