// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.libation;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookCraftingRecipePageModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class ImbuingTroughEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "imbuing_trough";

    public ImbuingTroughEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                The trough is where an item is put into a libation to take it in. It holds 2000 mB, and one item in its input slot. Its work does not wait for the light.""");

        this.recipeTab("recipe", "Imbuing Trough", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("imbuing_trough")));

        this.notebookPage("core", """
                An imbuing takes the libation only if it starts with the core the recipe asks for, link by link, with the same multiplicities. Whatever follows the core becomes the modifiers of the item. An imbuing takes 200 ticks.""");

        this.notebookPage("costs", """
                Some imbuings cost a fixed amount per item. Quickened clay takes 50 Ka of Unguent for each clay ball, and pitch takes 50 Ka of Bitumen for each charcoal.
                \\
                \\
                Axioms cost potency instead: every 250 Ka makes one level, up to three, and the item keeps the potency and the modifiers.""");

        this.notebookPage("leftovers", """
                If the libation cannot be used by the item in the trough, it stays in the trough as leftovers. A spout drains only those.""");

        this.scribePage("scribe",
                "Set the clay in the trough and pour the unguent. It listens, and it takes what it is given, a measure for each piece.");
    }

    @Override
    protected String entryName() {
        return "Imbuing Trough";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.IMBUING_TROUGH.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
