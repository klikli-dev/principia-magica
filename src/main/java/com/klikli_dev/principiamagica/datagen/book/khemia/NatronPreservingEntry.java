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

public class NatronPreservingEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "natron_preserving";

    public NatronPreservingEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "what natron dries, it keeps");
        this.notebookPage("notebook", "Salt with natron, then dry on the drying slab. Rotten flesh with natron crafts salted flesh, which dries into leather; knowing the Natron seshta is required first (see the entry condition).");
        this.craftingTab("recipe_salted_flesh", "Salted Flesh", "salted_flesh");
        this.dryingTab("recipe_leather", "Leather", "drying/salted_flesh", Items.LEATHER);
        this.notebookPage("food", "Any raw meat or fish with natron crafts salted meat (not edible); dried on the slab it becomes cured meat, a filling food (nutrition 6) that keeps well.");
        this.craftingTab("recipe_salted_meat", "Salted Meat", "salted_meat");
        this.dryingTab("recipe_cured_meat", "Cured Meat", "drying/salted_meat", ItemRegistry.CURED_MEAT.get());
    }

    @Override
    protected String entryName() {
        return "Natron Preserving";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("natron_preserving");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
