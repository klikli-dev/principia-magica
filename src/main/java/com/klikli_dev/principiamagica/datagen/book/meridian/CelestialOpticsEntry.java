// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.meridian;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class CelestialOpticsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "celestial_optics";

    public CelestialOpticsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "aim with your own eyes");
        this.notebookPage("notebook", "A Celestial Collector gathers sunlight by day and moonlight by night, or draws a ray from a lit Sunfire or Moonveil Lamp within three blocks horizontally and two vertically. A nearby lit lamp takes priority over natural sky light. Relay Mirrors redirect a beam across the chamber with a small attenuation per bounce.");
        this.notebookPage("aiming", "Use the Copper Stylus on any optical block to select it, then right-click another optic or the Meridian Dais to auto-aim straight at it. Right-click air to cancel. With an empty hand, right-click snaps an optic's horizontal heading to your look direction at level pitch. Crouch-scroll while looking at an optic (with the Stylus or an empty hand) to step its pitch up or down across seven angles, and sneak-click to lock or unlock it. Leave at least one empty block between consecutive optics and the Dais; rays that pass too close end in the error colour.");
        this.craftingTab("recipe_collector", "Celestial Collector", "celestial_collector");
        this.craftingTab("recipe_mirror", "Relay Mirror", "relay_mirror");
    }

    @Override
    protected String entryName() {
        return "Celestial Optics";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.CELESTIAL_COLLECTOR.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
