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

public class AxiomOfFellingEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "axiom_of_felling";

    public AxiomOfFellingEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        // TODO requires libation/imbuing_trough: the recipe below is imbued in the trough.
        this.notebookPage("notebook", """
                The second axiom is for the trees. A grove that a clay body has felled is a grove I do not have to fell myself.""");

        this.notebookPage("recipe", """
                **Making it.** Imbue an Axiom Tablet with a libation whose core is Shard · Sap. Then dry the wet axiom on the drying slab, in the light.""");

        this.notebookPage("grove", """
                **The grove.** The golem fells natural trees with an axe. A tree is natural when its leaves can still decay, so only trees with natural leaves are felled. It fells from the stump upward, beyond the footprint of its zone, up to 256 logs and trees up to 48 blocks tall. Player-built wood is never touched.""");

        this.notebookPage("replanting", """
                **Replanting.** Each stump gets a sapling, and bone meal goes to the sapling if the golem carries any. The sapling is the one that grows from the leaves of its tree: oak leaves give an oak sapling, azalea leaves an azalea, and mangrove leaves a propagule. Other woods give the sapling that carries their name, when there is one, so the leaves of a ruby tree give a ruby sapling.
                \\
                \\
                Leaves are left to decay. Saplings and sticks that fall into the zone are picked up.""");

        this.scribePage("scribe",
                "The grove was cut so that it would grow again. What is felled is not gone, it is only waiting to be planted.");
    }

    @Override
    protected String entryName() {
        return "Axiom of Felling";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.AXIOM_OF_FELLING.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
