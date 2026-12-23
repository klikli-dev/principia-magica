// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import net.minecraft.world.item.Items;

public class GlintsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "glints";

    public GlintsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the painted eye sees through sand");
        this.notebookPage("notebook", "With Sight active, suspicious sand and gravel glint on the surface above them, even under at most 2 blocks of cover, so buried sites show where to dig. The glint sits on the first air block above the cover, right over the find.");
    }

    @Override
    protected String entryName() {
        return "Glints in the Sand";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(Items.SUSPICIOUS_SAND);
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
