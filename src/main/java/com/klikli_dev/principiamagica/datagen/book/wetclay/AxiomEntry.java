// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.wetclay;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class AxiomEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "axioms";

    public AxiomEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook",
                "The scribe calls them *me*. I call them axioms: laws that need no proof, only obedience. A law is written into wet clay and holds once the clay is dry. Wet clay can still be persuaded. Dried clay cannot.");

        this.notebookPage("imbuing",
                "Set the tablet in the imbuing trough with a libation that starts with the core. Felling takes Shard and Sap, harvest takes Loam and Sap. Whatever follows the core is bound into the axiom as a modifier. Every 250 Ka makes one level of potency, up to three.");

        this.notebookPage("drying",
                "Then dry the wet axiom on the drying slab, in the light. It hardens into the axiom and keeps what it was given. Nothing dries in the dark.");

        this.notebookPage("modifiers",
                "Potency makes the golem faster at its work, 15 percent for each level above one. Modifiers shape it further. Silt gives endurance, two health for each strength. Gleam gives speed, 10 percent for each strength. Sap gives yield: each strength adds a 15 percent chance that a harvest yields one more. Ash gives reach: each strength lets the golem work half a block farther off. A compound counts for both of its parts.");

        this.scribePage("scribe",
                "Enki kept the decrees in his house in Eridu: the decree of the plough, the decree of the axe, the decree of kingship, the decree of the destruction of cities. Each could be held in the hand. Each could be given away.");
    }

    @Override
    protected String entryName() {
        return "Axioms";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.AXIOM_OF_HARVEST.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
