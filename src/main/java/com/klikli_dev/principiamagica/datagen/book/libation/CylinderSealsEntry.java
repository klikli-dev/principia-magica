// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.libation;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

/**
 * The cylinder seals: the limited-charge probes of the note, found in the field and recharged in the Imbuing Trough.
 * <p>
 * The entry hangs from the encrusted relics, which are the only way to find a seal. A seal is found in a relic like any other payload, and
 * needs an open decree to probe, so a newcomer finds only the ostraca at first.
 */
public class CylinderSealsEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "cylinder_seals";

    public CylinderSealsEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                The old scribes sealed their clay with a cylinder, rolled once across the wet surface. The cylinder carries one family of the Principles, or one polarity, and I have found six of them in the field so far. A seal does not read the note. It asks the note one question for every open gap at once.""");

        this.notebookPage("probe", """
                Set the seal in the offering slot of the Scribe's Desk and press the action. Each gap is asked whether its principle is in the seal's family, or of its polarity. Every candidate that gives the other answer cannot be the gap's principle, so it is crossed out in the same action. One charge is spent, and a seal that crosses out nothing new keeps its charge.""");

        this.notebookPage("recharge", """
                A spent seal recharges in the Imbuing Trough with a libation of clay, the Sap and Silt of a clay ball. Each charge takes its Ka, and the seal keeps its family or polarity. Three charges is the most a seal holds.""");

        this.scribePage("scribe",
                "A seal asks the note all its questions at once. It is only worth the clay if the note still has gaps to ask about.");
    }

    @Override
    protected String entryName() {
        return "Cylinder Seals";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.CYLINDER_SEAL.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
