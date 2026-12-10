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
        this.notebookPage("notebook", "vessels run passes on a libation: union, distillation and purification");
        this.notebookPage("limits", "pass times and vessel limits");
        this.scribePage("pouring", "a libation poured into the right vessel is changed");
        this.notebookPage("vessels", "vessels hold libations and run passes on them; craft a storage jar to begin with vessels");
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
