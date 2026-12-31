// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.meridian;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class MeridianDaisEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "meridian_dais";

    public MeridianDaisEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "to turn sky into craft");
        this.notebookPage("notebook", "The Meridian Dais is the focal stone of higher optical crafting. Place a centerpiece item upon the dais, converge one or more libation-charged celestial rays into its aperture ring, and strike it with the Copper Stylus to begin a ritual. Each phase needs its own ray: a single ray can serve only one phase.");
        this.notebookPage("structure", "Unlike a single-block basin, a Meridian court is arranged freely by the builder. How rays bend, which Lens Stands they pass through, and how cleanly the chamber is mirrored all shape the ritual. After every Lens Stand holding an ingredient the ray must be bent at a Relay Mirror, Libation Prism or Splitter/Combiner, and consecutive optics need at least one empty block between them.");
        this.craftingTab("recipe", "Meridian Dais", "meridian_dais");
    }

    @Override
    protected String entryName() {
        return "Meridian Dais";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.MERIDIAN_DAIS.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
