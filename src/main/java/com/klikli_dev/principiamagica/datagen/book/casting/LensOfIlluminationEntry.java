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

public class LensOfIlluminationEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "illumination";

    public LensOfIlluminationEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a mote of day, an eye in the dark");
        this.notebookPage("notebook", "Solar (Sun-Mote) places a floating, collisionless light source of light level 15 on the block face you aim at; sneaking throws the mote ahead along your look, still landing on the first block it meets or floating in mid-air within the collet's range. The Sun-Mote is permanent: it has no timer, water flows into its cell and waterlogs it instead of washing it away, and another block cannot replace it. Break it with a single left-click to put it out, or remove it by command or explosion. Lunar (Revealing Pulse) highlights nearby ores, containers and suspicious blocks through walls for a few seconds in a radius set by the collet.");
        this.notebookPage("pulse", "The revealing pulse scans only a bounded area and shows at most 48 targets; the collet widens its radius and prolongs its glow.");
        this.imbuingTab("recipe", "Lens of Illumination", "imbuing/lens_of_illumination", ItemRegistry.LENS_OF_ILLUMINATION.get());
    }

    @Override
    protected String entryName() {
        return "Lens of Illumination";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LENS_OF_ILLUMINATION.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
