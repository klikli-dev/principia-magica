// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class PrinciplesEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "principles";

    public PrinciplesEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                The Principles are the powers in a Ka. Four are primal and cannot be broken down. The compounds are made by joining two primals. These are the ones I can work with so far.""");

        this.notebookPage("primals", """
                **Silt**, foundation: the weight and permanence of earth, stone and clay.
                \\
                **Gleam**, radiance: the clarity of sky, light and polished things.
                \\
                **Sap**, vitality: the growth and moisture of plants and flesh.
                \\
                **Ash**, severing: the dryness and edge of things that have ended.""");

        this.notebookPage("opposites", """
                Each primal has an opposite. Silt is opposed to Gleam, and Sap is opposed to Ash. When opposed principles meet in a chain they do not annul. They sit side by side and keep their Ka, and union will not join them.""");

        this.notebookPage("light", """
                **In light**, two primals join into a compound: Silt and Sap make Loam. Silt and Ash make Shard. Gleam and Sap make Myrrh. Gleam and Ash make Glaze.""");

        this.notebookPage("darkness", """
                **In darkness**, two primals join into a compound: Silt and Sap make Mire. Silt and Ash make Bitumen. Gleam and Sap make Unguent. Gleam and Ash make Kohl.
                \\
                \\
                Each compound weighs 2, and keeps the polarity of the union that made it.""");

        this.notebookPage("compound_opposites", """
                Each compound is opposed to one other of its own polarity. Loam is opposed to Glaze, Shard to Myrrh, Mire to Kohl, and Bitumen to Unguent. Opposed compounds sit side by side in a chain, the same as primals.""");

        this.scribePage("scribe",
                "Four powers were bound at the beginning, and they were given in pairs. Each had its opposite set against it, so that nothing in the world would stand alone.");
    }

    @Override
    protected String entryName() {
        return "Principles";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(this.modLoc("textures/gui/book/icon/principles.png"));
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
