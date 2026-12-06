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

public class AxiomOfHarvestEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "axiom_of_harvest";

    public AxiomOfHarvestEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        // TODO requires libation/imbuing_trough: the recipe below is imbued in the trough.
        this.notebookPage("notebook", """
                The first axiom I wanted was for the fields. It walks the rows, gathers what is ripe and plants the seed again, so that the field keeps itself.""");

        this.notebookPage("recipe", """
                **Making it.** Imbue an Axiom Tablet with a libation whose core is Loam · Sap. Then dry the wet axiom on the drying slab, in the light.""");

        this.notebookPage("field", """
                **The field.** The zone is the soil of the field and the three blocks above it. The golem does one thing at a time: harvest first, then planting, then bone meal, then tilling. It harvests what is ripe, plants seeds on bare farmland, applies bone meal to the crops that take it, and clears obstructions from the field.
                \\
                \\
                Tilling needs a hoe in its hand, and only dirt with water within four blocks is tilled.""");

        this.notebookPage("crops", """
                **What it harvests.** A crop that grows with age, such as wheat, carrots and beetroot, is harvested when it is fully grown and replanted from its seed. Nether wart is harvested when grown and replanted from its seed.
                \\
                \\
                A sweet berry bush is picked and left in place. A gourd loses its fruit and keeps its stem. The top segments of a stacked plant are harvested, and the base stays so the plant regrows.""");

        this.notebookPage("supply", """
                It takes seeds and bone meal from supply chests and keeps what it carries. Seeds go on farmland, or on soul sand for nether wart.""");

        this.scribePage("scribe",
                "What is ripe is cut, and what is cut is sown again. The field does not end, it turns.");
    }

    @Override
    protected String entryName() {
        return "Axiom of Harvest";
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
