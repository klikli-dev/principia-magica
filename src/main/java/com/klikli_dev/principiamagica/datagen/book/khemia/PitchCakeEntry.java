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

public class PitchCakeEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "pitch_cake";

    public PitchCakeEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a fire that will not go out");
        this.notebookPage("notebook", "Two pitch pressed with charcoal craft a pitch cake: furnace fuel burning 6400 ticks, four times as long as coal. It leaves no crafting remainder, so a fire lift accepts it as fuel too.");
        this.craftingTab("recipe", "Pitch Cake", "pitch_cake");
    }

    @Override
    protected String entryName() {
        return "Pitch Cake";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.PITCH_CAKE.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
