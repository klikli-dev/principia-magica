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

public class GlazedLampEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "glazed_lamp";

    public GlazedLampEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a small sun for the workshop");
        this.notebookPage("notebook", "a clay lamp imbued with a Glaze libation burns without oil and lights the lab underground (light 12, enough for drying slab/wabet basin/crystallisation)");
        this.craftingTab("recipe_unfired", "Unfired Clay Lamp", "unfired_clay_lamp");
        this.smeltingTab("recipe_fired", "Clay Lamp", "smelting/clay_lamp");
        this.campfireTab("recipe_fired_campfire", "Clay Lamp", "campfire/clay_lamp");
        this.imbuingTab("recipe", "Glazed Lamp", "imbuing/glazed_lamp", ItemRegistry.GLAZED_LAMP.get());
        this.stage("lamp", s -> s
                .title("A lamp that needs no oil")
                .description("Obtain a glazed lamp")
                .obtain(ItemRegistry.GLAZED_LAMP.get()));
        this.notebookPage("modifiers", "Gleam brightens the lamp up to full light; Ash makes it a kiln light that speeds nearby drying slabs");
    }

    @Override
    protected String entryName() {
        return "Glazed Lamp";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.GLAZED_LAMP.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
