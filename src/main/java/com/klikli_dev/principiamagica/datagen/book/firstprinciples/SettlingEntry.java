// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;

public class SettlingEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "settling";

    public SettlingEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                When libations meet, the principles at the join decide what stacks. I have watched enough joins to write the rule down, and it is simple. Only the two principles touching each other matter.""");

        this.notebookPage("rules", """
                **Same principle:** the multiplicities stack. Silt meeting Silt becomes Silt², and the rest of the addition follows.
                \\
                \\
                **Anything else:** the addition is appended to the end, and the join is done.""");

        this.notebookPage("opposites", """
                Opposed principles do not annul. Sap meeting Ash sits beside it, and both keep their Ka. Nothing is lost at the join, and the chain grows instead.
                \\
                \\
                Union will not take an opposed pair, so opposites stay as they were joined, in light and in darkness alike.""");

        this.notebookPage("dissipation", """
                Operations dissipate Ka as well, a share lost each time they run. A union loses 20 percent, a purification 10 percent, and a distillation 5 percent.
                \\
                \\
                Joins lose nothing, and dissolving loses nothing either.""");

        this.scribePage("scribe",
                "Where a principle meets its opposite, neither is spent. They lie side by side, and the greater arts may yet bind them.");
    }

    @Override
    protected String entryName() {
        return "Settling";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(this.modLoc("textures/gui/book/icon/settling.png"));
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
