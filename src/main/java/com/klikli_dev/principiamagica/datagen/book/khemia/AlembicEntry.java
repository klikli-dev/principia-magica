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

public class AlembicEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "alembic";

    public AlembicEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "what rises is purer");
        this.notebookPage("notebook", "Distillation in the alembic runs at half the base pass time (50%): the first link moves to the end of the chain and settles there (Ash, Silt becomes Silt, Ash), so a chain needs at least two links; 5% of the Ka dissipates.");
        this.notebookPage("kiln", "A lit Kiln Lamp (a Glazed Lamp with Ash) within 4 blocks speeds up the distillation by 25% per Ash, up to twice as fast.");
        this.craftingTab("recipe", "Alembic", "alembic");
    }

    @Override
    protected String entryName() {
        return "Alembic";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.ALEMBIC.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
