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

public class DiscoveringGolemsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "discovering_golems";

    public DiscoveringGolemsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "clay that breathes and works");
        this.notebookPage("notebook", "A clay ball imbued in the Imbuing Trough with the exact Unguent chain (50 Ka) quickens into quickened clay. Craft a wooden golem body from it (see Golems) and give the placed golem an axiom to set it to work.");
        this.imbuingTab("recipe", "Quickened Clay", "imbuing/quickened_clay", ItemRegistry.QUICKENED_CLAY.get());
        this.stage("quickened", s -> s
                .title("Quickened clay")
                .obtain(ItemRegistry.QUICKENED_CLAY.get()));
        this.notebookPage("next", "the Golems chapter is now open");
    }

    @Override
    protected String entryName() {
        return "Discovering Golemancy";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.HEXAGON_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.GOLEM.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
