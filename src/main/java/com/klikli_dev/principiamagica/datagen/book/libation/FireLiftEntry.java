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

public class FireLiftEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "fire_lift";

    public FireLiftEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                Libation does not climb on its own. The Fire Lift carries it up, and it burns furnace fuel to do so. Its tank holds 500 mB.""");

        this.recipeTab("recipe_lift", "Fire Lift", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("libation_lift")));

        this.notebookPage("moving", """
                Every 10 ticks the lift moves 25 mB, into the next outlet of its column that takes it, in turn. Fuel burns only while libation moves: each portion uses 10 ticks of a burn. Without fuel, or without an outlet that takes libation, nothing moves and nothing burns. A redstone signal pauses it.""");

        this.recipeTab("recipe_riser", "Riser", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("libation_riser")));

        this.notebookPage("risers", """
                Stack up to eight risers on the lift. A riser is a pipe: a side with a connected channel is an outlet that feeds the channel, and the top of the column feeds a container or a pool set above it.""");

        this.scribePage("scribe",
                "The lift is the stair of the water. Fire is set beneath it, and the water climbs to the terrace.");
    }

    @Override
    protected String entryName() {
        return "Fire Lift";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LIBATION_LIFT.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
