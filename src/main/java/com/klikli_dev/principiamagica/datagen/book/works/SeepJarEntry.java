// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.works;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class SeepJarEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "seep_jar";

    public SeepJarEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a jar that weeps water");
        this.notebookPage("notebook", "An empty storage jar imbued with the exact Mire chain (100 Ka) becomes a seep jar; a jar holding libation is refused. Placed, it seeps 50 mB of water every 20 ticks into a 1000 mB tank and streams the water to every water-receiving block within five blocks of it — a libation slab's water slot, a cauldron, a tank of another making — the block directly below included, but never another seep jar. Several receivers share the water, and a stream of water arcs from the jar's mouth to each receiver. The water does not pour straight in: it flies along its stream and lands in the receiver only once the stream gets there, so a receiver downstream is still dry while the first water is on its way, and what is still flying lands after the stream has stopped. If its receiver is gone or full by then, the water comes back to the tank. A jar that has run dry waits until it holds 100 mB again before it streams, and then sends in batches instead of a permanent trickle. Set above a libation slab it keeps the slab filled, even with the slab a few blocks to the side.");
        this.imbuingTab("recipe", "Seep Jar", "imbuing/seep_jar", ItemRegistry.SEEP_JAR.get());
        this.stage("seep", s -> s
                .title("A jar that weeps")
                .description("Obtain a seep jar")
                .obtain(ItemRegistry.SEEP_JAR.get()));
        this.notebookPage("variants", "Mire chain plus Sap or Silt, once or twice, makes seep jar variants; the tank can only be drawn from (buckets and pipes take water out, nothing pours in), and a bucket takes a full 1000 mB when the tank holds that much. A comparator reads its fill level.");
        this.notebookPage("sap", "Mire chain plus Sap: faster seeping, 50% more per Sap link, 75 mB a cycle with one and 100 with two instead of 50.");
        this.imbuingTab("recipe_sap", "Seep Jar", "imbuing/seep_jar_sap", "imbuing/seep_jar_sap_2", ItemRegistry.SEEP_JAR.get());
        this.notebookPage("silt", "Mire chain plus Silt: larger store, 1000 mB more capacity per Silt link, 2000 mB with one and 3000 with two instead of 1000.");
        this.imbuingTab("recipe_silt", "Seep Jar", "imbuing/seep_jar_silt", "imbuing/seep_jar_silt_2", ItemRegistry.SEEP_JAR.get());
    }

    @Override
    protected String entryName() {
        return "Seep Jar";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SEEP_JAR.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
