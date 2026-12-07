// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.libation;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookCraftingRecipePageModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookTextPageModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class SpoutAndJarEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "spout_and_jar";

    public SpoutAndJarEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                A libation that stays in its tank is no use to me. It must be drawn off into a phial, a jar or another vessel. The spout, the tap and the storage jar are the ones I have made so far.""");

        this.recipeTab("recipe_spout", "Libation Spout", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("libation_spout")));

        this.page("spout", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("The Libation Spout");
        this.pageText("""
                A spout sits in front of a slab or an imbuing trough, and its open mouth drains the host into the block below. It is opened and shut by hand, or by redstone.
                \\
                \\
                On a trough it drains only the leftover libation that the item in it cannot use, so the rest stays for the item. A spout drains 25 mB every 10 ticks.
                """
        );

        this.recipeTab("recipe_tap", "Vessel Tap", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("vessel_tap")));

        this.page("tap", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("The Vessel Tap");
        this.pageText("""
                A brass tap drains a vessel the way a spout drains a slab. Its valve opens and closes with a click.
                \\
                \\
                A vessel that is still running its operation holds its contents until the operation is done. A finished result drains freely.
                """
        );

        this.recipeTab("recipe_storage", "Storage Jar", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("storage_jar")));

        this.notebookPage("storage", """
                The storage jar holds a libation unchanged and runs no operation. I keep leftovers in it until they are poured out or drained, and it holds up to 2000 mB.""");

        this.scribePage("scribe",
                "The jar keeps what is left over, and the spout gives back what is asked. Nothing is poured out that was not first put in.");

        this.page("sherds", () -> BookTextPageModel.create()
                .withTitle(this.context().pageTitle())
                .withText(this.context().pageText()));
        this.pageTitle("Fired Sherds");
        this.pageText("""
                A pottery sherd from the field holds a chain of its own. Held in hand, I can fire one into a storage jar. The jar takes up to four, one for each side of an old decorated pot, and the sherd is spent.
                \\
                \\
                Firing a sherd reads it in my lexicon, so I know its chain before I dissolve it. The fired sherds stay in the jar when it is carried, and their chains show in its tooltip.
                """
        );
    }

    @Override
    protected String entryName() {
        return "Spouts and Jars";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LIBATION_SPOUT.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
