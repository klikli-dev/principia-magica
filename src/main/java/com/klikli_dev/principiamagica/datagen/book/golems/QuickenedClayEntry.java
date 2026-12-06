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
import net.minecraft.world.item.Items;

public class QuickenedClayEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "quickened_clay";

    public QuickenedClayEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        // TODO requires libation/imbuing_trough and libation/steeping_jar: the quickened clay is imbued in the trough with unguent.
        this.notebookPage("notebook", """
                Clay holds a law, but law alone does not move. The old makers mixed flesh into their clay, the flesh of a god, if the tablets are to be believed. I have no such flesh. I have unguent instead, a dark compound that the steeping jar makes from Gleam and Sap, and the clay takes it the same way.""");

        this.notebookPage("imbuing", """
                Set a ball of clay in the imbuing trough with unguent, as the Libation chapter describes. The trough takes 50 Ka of unguent for each ball and gives back one quickened clay. The rest of the libation stays in the trough.""");

        // Obtained from the trough, not crafted: the trough's output does not count as crafting.
        this.stage("quickened", s -> s
                .title("Quickened clay")
                .obtain(ItemRegistry.QUICKENED_CLAY.get()));

        this.scribePage("scribe",
                "They slew We-ila, the god who had reason. In his flesh and blood they mixed the clay. From his flesh came the ghost, and the ghost remembered. So man was made, to bear the basket in the gods' place.");
    }

    @Override
    protected String entryName() {
        return "Quickened Clay";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.QUICKENED_CLAY.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
