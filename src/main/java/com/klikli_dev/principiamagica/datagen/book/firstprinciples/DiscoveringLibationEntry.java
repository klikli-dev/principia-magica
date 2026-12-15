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

public class DiscoveringLibationEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "discovering_libation";

    public DiscoveringLibationEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "water given offerings becomes a libation");
        this.notebookPage("notebook", "Fill a libation slab with water and place offerings on it: each dissolves in 40 ticks into a libation of its chain, joining the slab's tank. Profane items (no offering entry) never dissolve.");
        this.craftingTab("recipe", "Libation Slab", "libation_slab");
        this.craftingTab("recipe_spout", "Libation Spout", "libation_spout");
        this.notebookPage("spout", "A spout set into the slab pours the libation out into a jar below, 25 mB every 10 ticks, into an empty tank or one already holding the identical chain.");
        this.stage("slab", s -> s
                .title("A slab and a spout for the water")
                .description("Craft a libation slab and a libation spout")
                .craft(ItemRegistry.LIBATION_SLAB.get())
                .craft(ItemRegistry.LIBATION_SPOUT.get()));
        this.notebookPage("next", "the Khemia chapter is now open");
    }

    @Override
    protected String entryName() {
        return "Discovering Libation";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.HEXAGON_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LIBATION_SLAB.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
