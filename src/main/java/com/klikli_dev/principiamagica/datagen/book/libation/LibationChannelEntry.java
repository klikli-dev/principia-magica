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

public class LibationChannelEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "libation_channel";

    public LibationChannelEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                A channel carries libation sideways, from one place to the next. It runs along the channels beside it, around corners and through junctions, and it pours straight down only where a container or another channel is below.""");

        this.recipeTab("recipe", "Libation Channel", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("libation_channel")));

        this.notebookPage("seal", """
                Crouch-use an empty hand on a connected side to seal that side, and again to connect it. A channel holds up to 100 mB of one chain.""");

        this.scribePage("scribe",
                "Let the channel be cut in the brick, and let the water run along it as the river runs along its bed.");
    }

    @Override
    protected String entryName() {
        return "Libation Channel";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LIBATION_CHANNEL.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
