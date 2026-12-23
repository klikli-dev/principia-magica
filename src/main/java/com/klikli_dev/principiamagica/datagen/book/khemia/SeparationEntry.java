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

public class SeparationEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "separation";

    public SeparationEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "what was joined can be parted");
        this.notebookPage("notebook", "A vessel runs one pass on its libation, then holds the result as processed and takes no input until emptied: union in light (wabet basin) or dark (steeping jar), distillation (alembic) and purification (natron bed). A pass takes (100 + volume/10) ticks times the vessel's factor (wabet and natron bed 100%, alembic 50%, steeping jar 200%); the wabet basin also needs light 9 or more and runs at light/15 speed.");
        this.notebookPage("limits", "Every vessel holds chains of at most 4 links, multiplicity at most 3 per link and 2000 mB (the Sema Table's vases hold 1000 mB, its output 500 mB). Each pass dissipates Ka: union 20%, purification 10%, distillation 5%. Spouts and phials hold a vessel's libation back until its result is ready.");
        this.scribePage("pouring", "a libation poured into the right vessel is changed");
        this.notebookPage("vessels", "Vessels hold libations and run passes on them; a vessel refuses a libation it can never process (no unitable pair for a union, fewer than two links for distillation, a single link of one for purification). Craft a storage jar to begin with vessels.");
        this.stage("vessel", s -> s
                .title("A vessel to pour into")
                .craft(ItemRegistry.STORAGE_JAR.get()));
        this.notebookPage("next", "the vessel branch is now open");
    }

    @Override
    protected String entryName() {
        return "Separation";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.STAR_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("separation");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
