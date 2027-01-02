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

public class TravelAnchorEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "travel_anchor";

    public TravelAnchorEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the standing stone that carries far");
        this.notebookPage("notebook", "Place a Travel Anchor as a low plinth; every anchor is recorded per dimension so it can be chosen from anywhere in that dimension. Right-click the anchor (even with a Casting Stylus, unless sealing it with the Lens of Warding) to rename it, choose one of 24 icons, and pick a colour from the 16 dye swatches or a hex code; all are shown in the anchor list and on the world marker. Name Tags still rename it, and breaking and re-placing keeps its name, icon and colour. Names keep up to 32 characters; leave the name empty for 'Anchor (X, Y, Z)'.");
        this.notebookPage("walking", "Stand on an anchor and aim at another anchor to jump or right-click with empty hands (while not clicking a block with its own use) within 48 blocks, or Shift+Right-Click with empty hands to open a searchable list of anchors within 256 blocks; this costs no light. Stacked directly above or below each other, Travel Anchors also act like an elevator: press Jump to rise or Crouch to descend to the nearest usable anchor in that column without aiming or holding a stylus. The destination needs two blocks of clear headroom, must stay inside the world border, and is in the same dimension.");
        this.notebookPage("stylus", "With a Casting Stylus, the Lens of Passage in Solar mode (Anchor Step) right-clicks an aimed Travel Anchor within 48/64/96 blocks by collet, while Shift+Right-Click opens the searchable anchor list within 256 blocks, 512 blocks or unlimited by collet, spending Solar light scaled by distance and collet.");
        this.notebookPage("meridian", "Made on the Meridian Dais from an Alabaster Obelisk using Alabaster+Gleam and Kohl+Glaze rays with Lapis Lazuli and Brass Ingot (150 and 120 Ka).");
    }

    @Override
    protected String entryName() {
        return "Travel Anchor";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.TRAVEL_ANCHOR.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
