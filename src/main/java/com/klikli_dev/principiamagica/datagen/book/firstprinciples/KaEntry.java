// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class KaEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "ka";

    public KaEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                Everything I have touched has a Ka. It is the part of a thing that keeps it what it is, and it can be drawn out. Set an offering in water and its Ka goes into the water. What it carries there is a libation.""");

        this.notebookPage("chains", """
                A libation carries its Ka in order. That order is its chain, written front to back: SiltÂ² Â· Ash is two Silt, then one Ash. The small raised number is the multiplicity. A single unit has none, so Ash needs no mark. The dot only separates the links.""");

        this.notebookPage("volume", """
                Volume is how much I can pour. Divide the Ka by the weight of the chain and round down: that is the volume in mB. A primal weighs 1 and a compound weighs 2. A link weighs its multiplicity times its principle's weight, so SiltÂ² Â· Ash weighs 3. Three hundred Ka of it is 100 mB, one measure.
                \\
                \\
                Less than one mB of Ka is not a libation at all, and it is lost. Any Ka left over below a whole mB is kept.""");

        this.scribePage("scribe",
                "Every thing has a second self that follows it, the Ka. It is fed with offerings, and it grows lean when they are withheld.");
    }

    @Override
    protected String entryName() {
        return "Ka";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(this.modLoc("textures/gui/book/icon/ka.png"));
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
