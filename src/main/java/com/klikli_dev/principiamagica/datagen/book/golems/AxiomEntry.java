// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class AxiomEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "axioms";

    public AxiomEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        // TODO requires libation/imbuing_trough: the imbuing page below describes the trough, which belongs to the Libation category.
        this.notebookPage("notebook", """
                The scribe calls them *me*. I call them axioms: laws that need no proof, only obedience. A law is written into wet clay and holds once the clay is dry. Wet clay can still be persuaded. Dried clay cannot.""");

        this.notebookPage("imbuing", """
                An axiom is made by imbuing an axiom tablet in the imbuing trough with a libation. The core of the libation sets the job, and whatever follows the core is bound in as a modifier. Every 250 Ka of libation makes one level of potency, up to three. The trough and its libations are in the Libation chapter. The cores of the jobs are described with each job.""");

        this.notebookPage("drying", """
                Then dry the wet axiom on the drying slab in the light, as the Libation chapter describes. It keeps what it was given. Nothing dries in the dark.""");

        this.notebookPage("modifiers", """
                Potency makes the golem faster at its work, 15 percent for each level above one. Modifiers shape it further. Silt gives endurance, two health for each strength. Gleam gives speed, 10 percent for each strength. Sap gives yield: each strength adds a 15 percent chance that a harvest yields one more. Ash gives reach: each strength lets the golem work half a block farther off. A compound counts for both of its parts.""");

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
        return BookIconModel.create(this.modLoc("textures/gui/book/icon/axioms.png"));
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
