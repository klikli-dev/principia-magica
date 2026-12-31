// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.meridian;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class ChainRoutingEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "chain_routing";

    public ChainRoutingEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "order along the beam");
        this.notebookPage("notebook", "A Libation Prism holds a vessel of libation (T2 capacity). Any celestial beam passing through it takes on its exact Principle Chain. When a ritual step finishes, the required Ka is drawn directly from that prism. Only the last filled Libation Prism on a ray counts, and a filled prism resets the reagent order.");
        this.notebookPage("bends", "After every Lens Stand holding an item, bend the ray at a Relay Mirror, Libation Prism or Splitter/Combiner whose outgoing direction differs from the incoming one before the next Lens Stand or the Dais. An optic aimed straight ahead does not count. Leave at least one empty block between any two consecutive optics or the Dais. Splitter branches are separate rays, and libation and ingredients count only when placed after the split.");
        this.notebookPage("lenses", "Place reagent items inside Lens Stands along the charged beam before it reaches the Meridian Dais. Each ritual step checks the Principle Chain and the sequence of items along the ray in exact travel order. Each phase needs its own ray: one ray can carry one step only.");
        this.craftingTab("recipe_prism", "Libation Prism", "libation_prism");
        this.craftingTab("recipe_lens", "Lens Stand", "lens_stand");
    }

    @Override
    protected String entryName() {
        return "Chain Routing";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LIBATION_PRISM.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
