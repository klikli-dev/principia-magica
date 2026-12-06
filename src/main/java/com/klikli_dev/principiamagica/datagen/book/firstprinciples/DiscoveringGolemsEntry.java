// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.firstprinciples;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class DiscoveringGolemsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "discovering_golems";

    public DiscoveringGolemsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        // TODO requires libation/imbuing_trough and libation/steeping_jar: quickened clay is imbued in the trough, and the unguent comes from the steeping jar.
        this.notebookPage("notebook", """
                Clay on its own stays clay. I have spoiled enough of it to be sure. Unguent is what moves it: clay quickened with unguent stands up, and it sets to work when it is given a purpose.""");

        this.notebookPage("chapter", """
                The rest, how clay is quickened, given a purpose and set to work, is in the Golems chapter. Start with Quickened Clay: the imbuing trough quickens clay with unguent.""");

        this.scribePage("scribe",
                "They mixed the clay with what quickens it, and the clay rose and bore the basket. Anoint the clay, and let it stand.");
    }

    @Override
    protected String entryName() {
        return "Golemancy";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.GOLEM.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
