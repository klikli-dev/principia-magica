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
        this.notebookPage("notebook", "wet works dry on the slab in the light");
        this.craftingTab("recipe", "Drying Slab", "drying_slab");
        this.notebookPage("more", "the slab also dries mud and kelp");
        this.dryingTab("recipe_packed_mud", "Packed Mud", "drying/mud", Items.PACKED_MUD);
        this.dryingTab("recipe_dried_kelp", "Dried Kelp", "drying/kelp", Items.DRIED_KELP);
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
