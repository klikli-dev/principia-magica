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

public class DryingSlabEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "drying_slab";

    public DryingSlabEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                Nothing dries in the dark. The drying slab takes its speed from the light above it: full light dries in 400 ticks, and dimmer light is slower. Full light is daylight, or a torch set beside the slab, which gives the same speed by night. With no light at all, the item waits.""");

        this.recipeTab("recipe", "Drying Slab", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("drying_slab")));

        this.notebookPage("results", """
                A dried item keeps what it was given. A wet axiom dries into its axiom with its potency and modifiers, and an unfired clay phial dries into a clay phial.""");

        this.scribePage("scribe",
                "The wet word hardens in the sun. What is dried in the light is kept, and what is left in the dark is still wet.");
    }

    @Override
    protected String entryName() {
        return "Drying Slab";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.DRYING_SLAB.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
