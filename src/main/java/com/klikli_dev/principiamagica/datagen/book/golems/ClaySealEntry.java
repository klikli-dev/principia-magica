// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class ClaySealEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "clay_seal";

    public ClaySealEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a thin label for a container");
        this.notebookPage("notebook", "A clay seal is a thin label that sits on the side of an item container, such as a chest or a coffer. Clicking the seal works like clicking the container behind it. Crouch and right-click a placed seal with an empty hand to edit its settings. Crouch and right-click the air, or a block no seal can go on, with a seal in hand to edit it before it is placed: the settings go onto the placed seal. A stylus click on a seal always acts on the container behind it.");
        this.craftingTab("recipe", "Clay Seal", "clay_seal");
        this.notebookPage("sorting", "On a container that a golem keeps as sorted, a seal with Items or Attributes set decides what the container accepts. Items it does not match move only to a place that fits them better. Items sets which items the seal matches: the listed items, or with Exclude these items on, every item but them. With Match item data on, the match also compares their data, such as enchantments or names. On any other container the seal is a label only, and a seal without items or rules does not sort.");
    }

    @Override
    protected String entryName() {
        return "Clay Seals";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.CLAY_SEAL.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
