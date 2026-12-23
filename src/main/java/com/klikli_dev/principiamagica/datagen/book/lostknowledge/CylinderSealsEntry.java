// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.lostknowledge;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class CylinderSealsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "cylinder_seals";

    public CylinderSealsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the seal that asks a question");
        this.notebookPage("notebook", "A cylinder seal is found in encrusted relics, never crafted: it carries 3 charges and is attuned to one family (Silt, Gleam, Sap or Ash) or one polarity (light or dark). In the Scribe's Desk seal slot, one charge probes every open gap of the papyrus at once, asking whether each gap's principle is in its attunement, and crosses out every candidate that gives the other answer; a use that rules out nothing new is refused and keeps its charge. The last charge crumbles the seal, and it cannot be recharged.");
    }

    @Override
    protected String entryName() {
        return "Cylinder Seals";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.CYLINDER_SEAL.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
