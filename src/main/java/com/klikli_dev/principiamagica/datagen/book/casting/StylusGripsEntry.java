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

public class StylusGripsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "stylus_grips";

    public StylusGripsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the hand that steadies light");
        this.notebookPage("notebook", "The grip sets cast cooldown, phial and sip bonus, and remote lamp charging. Pitch-Wrapped (starter) is the baseline; Quickened shortens cast cooldowns to 75% and boosts light from pure phials and libation sips by 25%; Gilded has the same 75% cast cooldown but no phial bonus, and automatically draws light from nearby Sunfire and Moonveil Lamps.");
        this.craftingTab("recipe", "Pitch-Wrapped Grip", "pitch_wrapped_grip");
        this.imbuingTab("recipe_quickened", "Quickened Grip", "imbuing/quickened_grip", ItemRegistry.QUICKENED_GRIP.get());
        this.notebookPage("upgrade", "Combine a new grip with a Casting Stylus in a crafting grid to replace its handle; stored light, active mode and equipped lens are kept.");
        this.notebookPage("meridian", "The Gilded Grip is made on the Meridian Dais from a Quickened Grip using Myrrh+Gleam and Unguent rays with Gold Ingot, Brass Ingot and Honeycomb (150 Ka per step).");
    }

    @Override
    protected String entryName() {
        return "Stylus Grips";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.GILDED_GRIP.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
