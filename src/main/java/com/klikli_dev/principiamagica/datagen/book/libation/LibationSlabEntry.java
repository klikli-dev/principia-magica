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

public class LibationSlabEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "libation_slab";

    public LibationSlabEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                Water loosens. I learned it on the old offering table by the river: the bread was laid on the stone, the water was poured over it, and afterwards the bread was only bread. The table is the first vessel I know, and the Libation Slab is its copy.""");

        this.notebookPage("offerings", """
                A Libation Slab holds water and a queue of up to eight offerings. Set an offering on it and it dissolves, one item at a time, in about two seconds. Its Ka goes into the water, and the water it takes is one mB for each mB of libation.
                \\
                \\
                The libation waits on the slab until a spout, a tap or a phial draws it off.""");

        this.notebookPage("water", """
                Hold a container of water and use it on the slab to top the water up. The slab holds 1000 mB, and whatever does not fit is lost.
                \\
                \\
                Take the last offering back with an empty hand. The offering that is dissolving at the front stays until it has dissolved.""");

        this.recipeTab("recipe", "Libation Slab", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("libation_slab")));

        this.scribePage("scribe",
                "Lay the bread upon the table and pour the water. What the bread held goes into the water, and the water is carried away.");
    }

    @Override
    protected String entryName() {
        return "Libation Slab";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CATEGORY_START;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LIBATION_SLAB.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
