// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.libation;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class MetalRefiningEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "metal_refining";

    public MetalRefiningEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                The furnace still smelts raw ore as it always has, one ingot for each piece. The trough gives two for each piece, if the libation is right: raw iron with Shard, raw copper with Loam · Ash, and raw gold with Glaze · Gleam.""");

        this.notebookPage("costs", """
                Iron takes 500 Ka, copper 500 Ka and gold 1000 Ka. Like any crystallisation, the work needs light, and the chain must match exactly.""");

        this.scribePage("scribe",
                "The ore is the child of the stone. Lift the child out of the stone, and the metal shall stand in the light.");
    }

    @Override
    protected String entryName() {
        return "Metal Refining";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(this.modLoc("textures/gui/book/icon/metal_refining.png"));
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
