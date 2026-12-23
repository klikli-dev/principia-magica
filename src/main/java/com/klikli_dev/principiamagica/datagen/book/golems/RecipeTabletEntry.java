// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class RecipeTabletEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "recipe_tablet";

    public RecipeTabletEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a written pattern");
        this.notebookPage("notebook", "The Recipe Tablet holds the recipe a crafting golem makes. Craft it from a copper stylus and two clay balls. Right-click a golem with a tablet in hand to give the tablet to the golem. A tablet the golem already holds goes back to you, and the golem ends its current run first. Its pouch stays with the golem, and what it holds is walked back to storage.");
        this.craftingTab("recipe", "Recipe Tablet", "recipe_tablet");
        this.notebookPage("write", "Right-click a Recipe Tablet to write it. Its grid takes single items as ghost slots: an item from your cursor or from JEI sets the slot, and the slot keeps its item. The tablet's tooltip says what it makes. A blank tablet makes nothing, and a golem with a blank tablet reports that it has no recipe.");
        this.notebookPage("take_out", "Take a tablet out of a golem with its menu, in the tablet slot of the golem tab or of the job tab. The run ends at once, and the pouch stays with the golem. A golem without a crafting axiom still lets you take its tablet out.");
    }

    @Override
    protected String entryName() {
        return "Recipe Tablet";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.RECIPE_TABLET.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
