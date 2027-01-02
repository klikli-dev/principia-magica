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

public class LensOfPassageEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "passage";

    public LensOfPassageEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a step between standing stones");
        this.notebookPage("notebook", "Solar (Anchor Step) teleports you to a Travel Anchor: right-click goes to the anchor you aim at within 48/64/96 blocks by collet, and Shift+Right-Click opens a searchable list of all anchors in the dimension within 256 blocks, 512 blocks or unlimited by collet. Shift+Right-Click on a usable lamp or libation vessel with room in the tank sips light instead.");
        this.notebookPage("cost", "Anchor Step spends 25 Solar light plus 20 per 16 blocks of distance, capped at 5,000 before the collet's cost reduction, and charges only when the teleport succeeds. The destination anchor needs two clear blocks above it and must lie inside the world border.");
        this.notebookPage("lunar", "Lunar (Moon-Step) blinks you up to 12/15/18 blocks by collet along your look through gaps or thin walls, keeping your height when looking straight ahead and stepping onto low ledges, but never into unloaded chunks, outside the world border or inside blocks; it charges light only when a destination exists.");
        this.notebookPage("meridian", "Cut on the Meridian Dais from a Blank Lens using Glaze and Kohl rays with Ender Pearl and Lapis Lazuli (150 Ka per step, intensity 0.4 or higher).");
    }

    @Override
    protected String entryName() {
        return "Lens of Passage";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LENS_OF_PASSAGE.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
