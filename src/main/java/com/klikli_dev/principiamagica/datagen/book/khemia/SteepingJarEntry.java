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

public class SteepingJarEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "steeping_jar";

    public SteepingJarEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "union in the dark");
        this.notebookPage("notebook", "The steeping jar runs dark union without light, at twice the base pass time (200%): the first neighbouring pair of primal links from the front unites into its dark compound (Silt and Sap to Mire, Silt and Ash to Bitumen, Gleam and Sap to Unguent, Gleam and Ash to Kohl), and 20% of the Ka dissipates. Its lid closes while a pass runs.");
        this.notebookPage("kiln", "A lit Kiln Lamp (a Glazed Lamp with Ash) within 4 blocks speeds up the pass by 25% per Ash, up to twice as fast.");
        this.craftingTab("recipe", "Steeping Jar", "steeping_jar");
    }

    @Override
    protected String entryName() {
        return "Steeping Jar";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.STEEPING_JAR.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
