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

public class LensOfMendingEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "mending";

    public LensOfMendingEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "light that heals, light that drains");
        this.notebookPage("notebook", "Solar (Vital Ray) channels one uninterrupted soft ribbon while you hold use, healing players, your golems, tamed pets and villagers and clearing harmful effects and fire; light is spent only when there is something to mend. Shift+Right-Click is an instant self-heal, and sneaking while holding use turns the channel on yourself; at full health it still shows its gentle glow without spending light. Lunar (Withering Ray) channels a dark flowing ribbon that damages living mobs, deals double damage to undead and heals you for part of the damage dealt to the living, and makes the target glow.");
        this.notebookPage("meridian", "Cut on the Meridian Dais from a Blank Lens using a Myrrh+Unguent ray with Honeycomb and Gold Ingot (150 Ka).");
    }

    @Override
    protected String entryName() {
        return "Lens of Mending";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LENS_OF_MENDING.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
