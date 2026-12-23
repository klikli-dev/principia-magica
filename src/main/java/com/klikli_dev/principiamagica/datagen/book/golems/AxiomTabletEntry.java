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

public class AxiomTabletEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "axiom_tablet";

    public AxiomTabletEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a blank law");
        this.notebookPage("notebook", "The blank tablet that becomes an axiom: craft it from a copper stylus and quickened clay (the stylus is returned after crafting). Imbued in the trough it becomes a wet axiom, which dries into an axiom.");
        this.craftingTab("recipe", "Axiom Tablet", "axiom_tablet");
        this.stage("axiom_tablet", s -> s
                .title("An axiom tablet")
                .craft(ItemRegistry.AXIOM_TABLET.get()));
        this.notebookPage("next", "imbue the tablet to write a law on it");
    }

    @Override
    protected String entryName() {
        return "Axiom Tablet";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.AXIOM_TABLET.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
