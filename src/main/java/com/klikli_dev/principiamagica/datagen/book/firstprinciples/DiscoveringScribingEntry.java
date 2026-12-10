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

public class DiscoveringScribingEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "discovering_scribing";

    public DiscoveringScribingEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the scribes who finished the unfinished texts");
        this.notebookPage("notebook", "readings are knowledge, and a seshta is an unfinished text a scribe completes");
        this.craftingTab("recipe", "Scribe's Desk", "scribes_desk");
        this.stage("desk", s -> s
                .title("A desk of one's own")
                .craft(ItemRegistry.SCRIBES_DESK.get()));
        this.notebookPage("next", "the Lost Knowledge chapter is now open");
    }

    @Override
    protected String entryName() {
        return "Discovering the Scribe's Art";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.HEXAGON_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SCRIBES_DESK.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
