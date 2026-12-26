// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class CofferEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "coffer";

    public CofferEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a box for what golems sort");
        this.notebookPage("notebook", "A coffer holds items for golems to sort into. The clay coffer has 36 slots, the pitch-lined coffer 54 and the glazed coffer 78. Each coffer is one block, and neighbouring coffers never merge. It opens like a chest while a player or a golem looks into it, and it keeps its name when it is placed. Breaking a coffer drops its items, and the coffer item keeps only its name.");
        this.craftingTab("recipe_clay", "Clay Coffer", "clay_coffer");
        this.notebookPage("pitch", "Imbue a clay coffer with the exact Bitumen, Silt chain (100 Ka) to get the pitch-lined coffer. Gravel in a Steeping Jar gives both principles. The imbuing result is a new coffer, so its name is not kept.");
        this.imbuingTab("recipe_pitch", "Pitch-Lined Coffer", "imbuing/pitch_lined_coffer", ItemRegistry.PITCH_LINED_COFFER.get());
        this.notebookPage("glazed", "Imbue a pitch-lined coffer with the exact Loam, Bitumen, Glaze chain (200 Ka) to get the glazed coffer. Dirt in a Wabet Basin gives Loam, flint in a Steeping Jar gives Bitumen, a feather in a Wabet Basin gives Glaze. Join them in that order at the Sema Table.");
        this.imbuingTab("recipe_glazed", "Glazed Coffer", "imbuing/glazed_coffer", ItemRegistry.GLAZED_COFFER.get());
    }

    @Override
    protected String entryName() {
        return "Coffers";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.CLAY_COFFER.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
