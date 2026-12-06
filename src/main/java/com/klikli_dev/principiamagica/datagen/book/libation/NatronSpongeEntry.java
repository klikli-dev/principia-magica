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

public class NatronSpongeEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "natron_sponge";

    public NatronSpongeEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                A natron sponge blots a vessel dry. Right-click a container that holds libation with it, and all of the libation is taken out and discarded. Use it when a libation is wrong and must go.""");

        this.recipeTab("recipe", "Natron Sponge", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("natron_sponge")));

        this.notebookPage("limits", """
                A vessel that is in the middle of its pass refuses the sponge, and says so. A vessel that holds raw input waiting for its pass, or a finished result, gives up everything it holds. An empty vessel gives nothing.
                \\
                \\
                A libation channel does not take the sponge at all.""");

        this.scribePage("scribe",
                "Let the sponge be pressed into the vessel, and let what is blotted not return.");
    }

    @Override
    protected String entryName() {
        return "Natron Sponge";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.NATRON_SPONGE.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
