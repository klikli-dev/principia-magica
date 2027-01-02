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

public class StylusEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "the_stylus";

    public StylusEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the cut reed and the copper wedge");
        this.notebookPage("notebook", "The copper stylus is the scribe's tool for golems: use it on a golem to mark and edit its workplace (footprints between two corners, container links, picked-up corners), and to pick a placed golem back up. It is also a crafting ingredient for golem bodies and tablets, and for the Casting Stylus.");
        this.craftingTab("recipe", "Copper Stylus", "copper_stylus");
        this.stage("wedge", s -> s
                .title("A wedge of copper")
                .craft(ItemRegistry.COPPER_STYLUS.get()));
        this.notebookPage("crafting", "The stylus is a crafting tool that is not used up by most crafting recipes: they return it to your inventory after crafting. Crafting a Casting Stylus is the exception, consuming the copper stylus as the core of the new tool.");
    }

    @Override
    protected String entryName() {
        return "The Stylus";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.COPPER_STYLUS.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
