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
        this.notebookPage("notebook", "A clay seal is a thin label that sits on the side of an item container, such as a chest or a coffer. Clicking the seal works like clicking the container behind it. A stylus right-click on a seal opens its settings. With a golem selected, the same click acts on the container behind the seal instead.");
        this.craftingTab("recipe", "Clay Seal", "clay_seal");
        this.notebookPage("sorting", "On a container that a golem keeps as sorted, a seal with Items or Attributes set decides what the container accepts. Items it does not match move only to a place that fits them better. On any other container the seal is a label only, and a seal without entries does not sort.");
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
