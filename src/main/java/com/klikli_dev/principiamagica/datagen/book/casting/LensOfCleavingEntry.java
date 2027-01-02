// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.casting;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class LensOfCleavingEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "cleaving";

    public LensOfCleavingEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the seam that opens");
        this.notebookPage("notebook", "Hold right-click while aiming at a block to mine it with one continuous cutting ray that sends drops straight to your inventory; the ray always shows while held and mines the first valid block it reaches, or keeps running harmlessly when there is no target or the block cannot be mined with the collet's tool or protections. Light is spent only while the ray is actually cutting a block. Solar (Smelting Beam) smelts every drop as a furnace would and grants the smelting experience; Lunar (Silk Beam) applies Silk Touch and drops the block itself. Container contents and special block drops are collected too.");
        this.notebookPage("collet", "The Brass Collet mines as an iron pickaxe, Glazed as diamond and Lapis as netherite; higher collets also raise range and mining speed and lower light cost. With the Brass Collet stone breaks in about a quarter of a second, while obsidian is still a long job even for better collets.");
        this.imbuingTab("recipe", "Lens of Cleaving", "imbuing/lens_of_cleaving", ItemRegistry.LENS_OF_CLEAVING.get());
    }

    @Override
    protected String entryName() {
        return "Lens of Cleaving";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LENS_OF_CLEAVING.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
