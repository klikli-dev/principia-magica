// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookCraftingRecipePageModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookTextPageModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class ImprintTabletEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "imprint_tablet";

    public ImprintTabletEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        // TODO requires first_principles/the_stylus: the recipe below takes the copper stylus.
        this.notebookPage("notebook", """
                A field is a shape of land, and a shape can be copied. The imprint tablet holds the boundaries and chests of one field, so that another golem can be given the same work without carving every corner again.""");

        this.recipeTab("recipe", "Imprint Tablet", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("imprint_tablet")));

        this.page("copying", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("Copying a Field");
        this.pageText("""
                Right-click an owned golem with an empty imprint tablet to copy its workplace: its boundaries and linked chests, measured from its anchor. Only the field is copied. The axiom and the job stay with the golem.
                \\
                \\
                Right-click another owned golem to paste the copy onto it. The paste replaces that golem's boundaries and links. Its options are kept.
                """
        );

        this.page("clearing", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("Clearing the Copy");
        this.pageText("""
                Crouch and right-click with the tablet to clear the copy. The tooltip shows how many boundaries and chests it holds.
                """
        );

        this.scribePage("scribe",
                "The field was measured once, and its measure was pressed into clay. The clay was pressed into a second field, and both keep the same bounds.");
    }

    @Override
    protected String entryName() {
        return "Imprint Tablet";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.IMPRINT_TABLET.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
