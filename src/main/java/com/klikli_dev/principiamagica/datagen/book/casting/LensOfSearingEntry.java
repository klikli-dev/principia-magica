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

public class LensOfSearingEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "searing";

    public LensOfSearingEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a lance of noon, a crescent of dusk");
        this.notebookPage("notebook", "Hold right-click with the lens to channel one uninterrupted ray. Solar (Solar Lance) is a continuous white-gold ray that damages the first mob it hits and sets it alight, for 20-block base range; light is spent only on a hit that lands, about 8 damage per second at 20 light per hit at the base tier. In Lunar mode the channel instead fires a Lunar Crescent repeatedly at its cast rate: a silver blade that pierces every mob along its path, damages it and applies Slowness and Weakness, for 16-block base range.");
        this.notebookPage("parts", "The collet increases range and damage and lowers light cost; the grip shortens the time between lance pulses and crescent shots. The lance costs 20 light per landed hit and the crescent 25 per shot, both scaled by the collet.");
        this.imbuingTab("recipe", "Lens of Searing", "imbuing/lens_of_searing", ItemRegistry.LENS_OF_SEARING.get());
    }

    @Override
    protected String entryName() {
        return "Lens of Searing";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LENS_OF_SEARING.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
