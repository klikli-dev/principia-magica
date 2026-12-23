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
import net.minecraft.world.item.Items;

public class DryingSlabEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "drying_slab";

    public DryingSlabEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the sun finishes what the water began");
        this.notebookPage("notebook", "Place a wet item on the drying slab: it dries in the light above it, full speed at light 12 (a torch beside the slab is enough), slower in dimmer light and not at all in darkness. Most drying takes 400 ticks at full light; an encrusted relic takes 1200. Drying keeps an item's imbuement.");
        this.craftingTab("recipe", "Drying Slab", "drying_slab");
        this.notebookPage("kiln", "A lit Kiln Lamp (a Glazed Lamp with Ash) within 4 blocks speeds up the drying: 25% faster per Ash, up to twice as fast. See Glazed Lamp.");
        this.notebookPage("more", "The slab also dries mud into packed mud, kelp into dried kelp and sugar cane into paper: each cane gives two paper, 400 ticks at full light like the rest.");
        this.dryingTab("recipe_packed_mud", "Packed Mud", "drying/mud", Items.PACKED_MUD);
        this.dryingTab("recipe_dried_kelp", "Dried Kelp", "drying/kelp", Items.DRIED_KELP);
        this.dryingTab("recipe_paper", "Paper", "drying/sugar_cane", Items.PAPER);
    }

    @Override
    protected String entryName() {
        return "Drying Slab";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.DRYING_SLAB.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
