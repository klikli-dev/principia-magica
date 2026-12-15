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

public class UnguentSalveEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "unguent_salve";

    public UnguentSalveEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "balm for the wounded");
        this.notebookPage("notebook", "A honeycomb imbued with the exact Unguent chain (100 Ka) becomes an unguent salve (stacks of 16): using it on yourself (about 1.6 seconds) heals 6 HP and cures Poison.");
        this.imbuingTab("recipe", "Unguent Salve", "imbuing/unguent_salve", ItemRegistry.UNGUENT_SALVE.get());
        this.stage("salve", s -> s
                .title("A salve for wounds")
                .description("Obtain an unguent salve")
                .obtain(ItemRegistry.UNGUENT_SALVE.get()));
        this.notebookPage("golems", "Right-click a golem with a salve instead: every golem within 8 blocks is fully healed and one salve is consumed.");
        this.notebookPage("variants", "Unguent chain plus Sap or Silt, once or twice, makes salve variants with stronger self-use effects; the golem repair is the same for every variant.");
        this.notebookPage("sap", "Unguent chain plus Sap: +2 HP healed per Sap link, 8 HP with one and 10 with two instead of 6.");
        this.imbuingTab("recipe_sap", "Unguent Salve", "imbuing/unguent_salve_sap", "imbuing/unguent_salve_sap_2", ItemRegistry.UNGUENT_SALVE.get());
        this.notebookPage("silt", "Unguent chain plus Silt: Absorption for 30 seconds on self-use, level I with one Silt link and II with two.");
        this.imbuingTab("recipe_silt", "Unguent Salve", "imbuing/unguent_salve_silt", "imbuing/unguent_salve_silt_2", ItemRegistry.UNGUENT_SALVE.get());
    }

    @Override
    protected String entryName() {
        return "Unguent Salve";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.UNGUENT_SALVE.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
