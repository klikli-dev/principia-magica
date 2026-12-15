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

public class KohlVariantsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "kohl_variants";

    public KohlVariantsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "each pigment sees its own");
        this.notebookPage("notebook", "Kohl makeup variants: an unfired clay phial imbued with the Kohl chain plus one primal makes a variant, and the doubled primal a stronger one; any other chain crafts nothing. The base Kohl makeup recipe is in the Kohl Makeup entry.");
        this.notebookPage("gleam", "Kohl chain plus Gleam once or twice: while Sight lasts, also Night Vision; one Gleam link is enough for the vision, the second adds nothing but cost.");
        this.imbuingTab("recipe_gleam", "Kohl Makeup", "imbuing/kohl_makeup_gleam", "imbuing/kohl_makeup_gleam_2", ItemRegistry.KOHL_MAKEUP.get());
        this.notebookPage("sap", "Kohl chain plus Sap once or twice: the gaze reaches 2 blocks further per Sap link during Sight, 4 blocks with the doubled variant.");
        this.imbuingTab("recipe_sap", "Kohl Makeup", "imbuing/kohl_makeup_sap", "imbuing/kohl_makeup_sap_2", ItemRegistry.KOHL_MAKEUP.get());
        this.notebookPage("silt", "Kohl chain plus Silt once or twice: ores (c:ores) within 4 blocks plus 2 per Silt link glint through the cover while Sight lasts, like suspicious sand and gravel, only warm-tinted: 6 blocks for one link and 8 for two, capped at 12.");
        this.imbuingTab("recipe_silt", "Kohl Makeup", "imbuing/kohl_makeup_silt", "imbuing/kohl_makeup_silt_2", ItemRegistry.KOHL_MAKEUP.get());
    }

    @Override
    protected String entryName() {
        return "Kohl Variants";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return this.texIcon("kohl_variants");
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
