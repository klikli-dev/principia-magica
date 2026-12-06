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

public class ClayPhialEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "clay_phial";

    public ClayPhialEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                A libation cannot be carried in the hand. It needs a vessel, and the clay phial is the smallest one I have. It holds 250 mB of a single libation, and it stacks sixteen to a stack.""");

        this.notebookPage("using", """
                Use an empty phial on a container to fill it from the container, up to 250 mB. Use a full phial on a container to pour into it. Crouch-use a phial on a container to top the phial up from the container instead.
                \\
                \\
                A phial that holds a libation can take only the same chain. A container that cannot process what the phial holds says why.""");

        this.recipeTab("recipe", "Unfired Clay Phial", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("unfired_clay_phial")));

        this.notebookPage("firing", """
                An unfired phial is only clay. Fire it in a furnace, or cook it on a campfire, and it becomes a clay phial. Or set it on the drying slab in the light, and it dries into one.""");

        this.scribePage("scribe",
                "The potter shaped the vessel small enough for one hand, and fired it so that the water would not seep. Carry what you need in the clay.");
    }

    @Override
    protected String entryName() {
        return "Clay Phial";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.CLAY_PHIAL.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
