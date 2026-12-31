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

public class MaatAndIsfetEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "maat_and_isfet";

    public MaatAndIsfetEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "order resists the slip");
        this.notebookPage("notebook", "A well-balanced court raises Ma'at, countering the ritual's Isfet. Convergence symmetry, matched bounce counts across branches, lit Censers, and mirrored pairs of obelisks all steady the aperture ring.");
        this.notebookPage("obelisks", "Stack three matching obelisk blocks to form a complete obelisk. Mirrored pairs of the same kind and height around a Meridian Dais steady the ritual: Alabaster raises Ma'at, Brass hastens step speed and Lapis reduces Ka cost. Incomplete stacks do nothing, and an unmatched complete obelisk weakens Ma'at.");
        this.notebookPage("isfet", "When net Isfet rises above zero, the aperture tilts and disturbances may occur: a Refraction Slip knocks an optic off-axis until re-aimed, Ka Bleed vents Ka from the active prism, Sky Backlash lashes nearby builders, or a Reagent Fracture drops a Lens Stand item.");
    }

    @Override
    protected String entryName() {
        return "Ma'at and Isfet";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.ALABASTER_OBELISK.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
