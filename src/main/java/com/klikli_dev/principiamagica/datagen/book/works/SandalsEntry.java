// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.works;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class SandalsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "sandals";

    public SandalsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the messenger's sandals");
        this.notebookPage("notebook", "Leather boots imbued with the exact Sap chain (100 Ka) become sandals: leather-like protection for the feet and, worn, 5% more movement speed even without any extra principles.");
        this.imbuingTab("recipe", "Sandals", "imbuing/sandals", ItemRegistry.SANDALS.get());
        this.stage("sandals", s -> s
                .title("Light feet")
                .description("Obtain sandals")
                .obtain(ItemRegistry.SANDALS.get()));
        this.notebookPage("variants", "Sap chain plus more Sap, Gleam or Silt makes sandal variants: each extra primal link adds its own effect while worn, and the doubled link doubles it (within caps).");
        this.notebookPage("sap", "Extra Sap: 5% more movement speed per Sap link, 10% with two, on top of the sandals' own 5%.");
        this.imbuingTab("recipe_sap", "Sandals", "imbuing/sandals_sap", "imbuing/sandals_sap_2", ItemRegistry.SANDALS.get());
        this.notebookPage("gleam", "Extra Gleam: +0.5 step height per Gleam link while worn, +1.0 with two.");
        this.imbuingTab("recipe_gleam", "Sandals", "imbuing/sandals_gleam", "imbuing/sandals_gleam_2", ItemRegistry.SANDALS.get());
        this.notebookPage("silt", "Extra Silt: +1.5 safe fall distance per Silt link while worn, +3.0 with two, for softer landings.");
        this.imbuingTab("recipe_silt", "Sandals", "imbuing/sandals_silt", "imbuing/sandals_silt_2", ItemRegistry.SANDALS.get());
    }

    @Override
    protected String entryName() {
        return "Sandals";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SANDALS.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
