// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.meridian;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class SplitterPrismEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "splitter_prism";

    public SplitterPrismEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "one ray, twin paths");
        this.notebookPage("notebook", "A Splitter Prism divides an incoming beam into twin symmetric rays aimed outward to either side of its heading, ideal for balanced multi-branch courts or feeding separate Libation Prisms from a single Collector. The two branches count as separate rays, and libation and ingredients count for a phase only when placed after the split; nothing on the shared trunk counts for a branch.");
        this.notebookPage("combiner", "Sneak-right-click the Splitter Prism with an empty hand to switch it into Combiner mode, channeling converging rays of the same sky into one strengthened beam. The merged ray is one ray and can serve at most one phase; libation and ingredients before the merge do not count, so place them after the Combiner.");
    }

    @Override
    protected String entryName() {
        return "Splitter Prism";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SPLITTER_PRISM.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
