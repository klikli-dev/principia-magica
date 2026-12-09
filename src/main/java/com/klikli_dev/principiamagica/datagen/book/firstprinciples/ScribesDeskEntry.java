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
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class ScribesDeskEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "scribes_desk";

    public ScribesDeskEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                The river gives me papyruses that are never whole. Each is a seshta: the line of principles that some substance is made of, the readings of its items joined by the principles of the processes between them. Holes have been punched in it where the knowledge was lost. The scribe's desk is where I fill them.""");

        this.recipeTab("recipe", "Scribe's Desk", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("scribes_desk")));

        this.notebookPage("seshta", """
                **Seshta** is the lector priests' word for a secret, a mystery: the hidden things kept in the House of Life, guarded by the masters of secrets. Each seshta in this book is a chain of principles with gaps lost. The book sells its papyrus for a sugar cane: the natron entry sells the papyrus of the Seshta of Natron once it has been read. A papyrus has no gaps until it is first used, at this desk or in hand, and then its gaps are its own. A lost papyrus is sold again in the book for a sugar cane. The holes in a seshta are its **gaps**. A gap has a principle, and only the desk knows which one. Fill every gap, and the seshta is revealed.""");

        this.notebookPage("marks", """
                I learn a gap by probing it. Select the gap first, a probe is spent on that gap alone. Each probe is a row in my probe table, and the table shows the probes of the selected gap, newest first. Every row holds one **mark**:
                \\
                \\
                **Exact** when its principle is the gap's own.
                \\
                **Twin** when it has the same primals in the other aspect, Loam against Mire.
                \\
                **Kin** when it shares a primal.
                \\
                **None** when it shares nothing.
                \\
                \\
                A mark is about the whole item: one of its principles is exact, twin, kin, or none relates to the answer. It says nothing about where a chain fits. A **none** mark also rules out, for that gap, every principle that shares a primal with the probe. I can restore one by hand.""");

        this.notebookPage("sacrifice", """
                Select an open gap, put an item in the offering slot and press the action button. The item is consumed, and it never fills a gap. It becomes a new row in the probe table, on the selected gap, with the best mark its principles give that gap. Its reading is mine from then on, if I had not read it before. Profane things hold nothing for the desk and are refused. Trying the same principles on the same gap again is refused, and nothing is consumed: the mark would be the same.
                \\
                \\
                Click the selected gap again to deselect it. Without a selected gap, the desk cannot be probed.""");

        this.notebookPage("pour", """
                A phial poured into the desk is spent, and the phial comes back empty. If its chain fills the selected gap, that place is filled. If it fits only elsewhere, or not at all, the chain becomes a row of the probe table, on the selected gap, and the phial is still spent. Pouring the same chain on the same gap again is refused, and the phial stays full.""");

        this.notebookPage("readings", """
                My readings are listed beside the desk. A reading fills a gap only when its whole chain lines up with the links I already know beside that gap. Only those that fit somewhere are listed, the ones that fit at the selected gap first. A click on one fills the place covering the selected gap, for nothing, and the reading is used up for good: it leaves the list, on every papyrus. One that fits only elsewhere is dimmed and cannot be clicked until one of its gaps is selected.
                \\
                \\
                Cross out a candidate in a gap's grid when it cannot be right. A click on it again brings it back.""");

        this.notebookPage("solved", """
                When every gap is filled, the seshta is revealed. Right-click it in hand to read it. The reading opens what the seshta was for, and it stays with me as the record. Reading it again changes nothing, and it says so.""");

        this.scribePage("scribe",
                "Sit with the papyrus and the pen. The gaps are the words that were forgotten, and they answer to what is poured into the desk, and not to what is wished.");
    }

    @Override
    protected String entryName() {
        return "Scribe's Desk";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SCRIBES_DESK.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
