// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookCraftingRecipePageModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class SightEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "sight";

    public SightEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                I have been trying to read the principles in things by looking alone, and I cannot. The eye is not made for it. The old scribe wrote that the eye needs help, and named the help: kohl.""");

        this.notebookPage("kohl", """
                **Kohl** is the means of sight. Anoint the eyes with it and they open. While the kohl lasts, I see the principles within things.
                \\
                \\
                Without it, an offering is made blind. The principles stay hidden, and the most I can read is "Unknown Principle".""");

        this.notebookPage("kohl_compound", """
                Kohl is a dark compound, a union of Gleam and Ash made in darkness.""");

        this.recipeTab("recipe_crude", "Crude Kohl", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("crude_kohl")));

        this.notebookPage("crude", """
                Crude kohl is soot and fat, ground together: charcoal and bone meal, mixed in an empty clay phial. It is poor, but it opens the eyes for a minute. The phial comes back empty.""");

        this.notebookPage("makeup", """
                Proper kohl makeup is imbued in the imbuing trough, from a kohl core: set an unfired phial in the trough with a libation that begins with kohl. The potency of the imbuing sets how long the sight lasts, three minutes for each level. The phial comes back empty when it is used.""");

        this.notebookPage("eye", """
                While the sight lasts, an eye opens beside the hotbar, as a tenth slot. Scroll past the ninth slot, or press the eye key, to select it, then hold the eye on a thing for a moment to read it. In the inventory screens, an eye slot beside the hotbar row turns the cursor into an eye, and hovering a stack reads it. Clicking anywhere leaves the eye.""");

        this.notebookPage("excavation", """
                While the sight lasts, the ground tells me what it hides. Suspicious sand and gravel show a faint gleam through a block or two of earth, so I can find the buried finds before I dig. Hold the eye on the suspicious ground, and it says what the find leans toward: the principle of its site, and whether that principle answers a gap in the seshta I am working on.""");

        this.scribePage("scribe",
                "Let the eyes be painted with the black of the far lands, and the hidden things shall be seen. Who goes forth without it goes forth blind.");
    }

    @Override
    protected String entryName() {
        return "Sight";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(this.modLoc("textures/gui/book/icon/sight.png"));
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
