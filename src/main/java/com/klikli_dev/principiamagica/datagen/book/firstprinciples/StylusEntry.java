// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookCraftingRecipePageModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookTextPageModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class StylusEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "the_stylus";

    public StylusEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        // TODO: the stylus also configures machines (libation taps and drains). That is not implemented yet, so the text describing
        // it was removed from the Uses page. Restore it here together with the machines.
        this.notebookPage("notebook", """
                A cut reed would do, but copper holds its edge. This is the scribe's stylus. It marks what needs marking, and it is the tool the tablets are written with. Much of what follows needs one in my hand.""");

        this.recipeTab("recipe", "Copper Stylus", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("copper_stylus")));

        // The pages below are read once the stylus is crafted
        this.stage("wedge", s -> s
                .title("A wedge of copper")
                .craft(ItemRegistry.COPPER_STYLUS.get()));

        this.scribePage("scribe",
                "The reed is cut, the clay is wet, the word goes in. What is pressed in the clay does not leave it.");

        this.page("crafting", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("Crafting");
        this.pageText("""
                The stylus is never used up in a recipe. It returns to your grid after every recipe it takes part in.
                \\
                \\
                It is an ingredient in the Axiom Tablet and the Imprint Tablet, each with quickened clay, and in the body of the Wooden Golem.
                """
        );

        this.page("golems", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("Golems");
        this.pageText("""
                With a golem selected, the stylus is the scribe's hand for its work: it selects the golem, carves its boundary, lifts its corners, erases boundaries, and links its chests. These are set out in the Golems chapter, mostly in its part on boundary stones (kudurru).
                """
        );
    }

    @Override
    protected String entryName() {
        return "The Stylus";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.COPPER_STYLUS.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
