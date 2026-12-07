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
 * Hints on what each excavation site tends to yield. The finds are rolled per site, see {@code FindProfiles}, so each page names the
 * principles and the readings the site leans toward. The entry hangs from the encrusted relics.
 */
public class ExcavationSitesEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "excavation_sites";

    public ExcavationSitesEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                Every ruin was kept by someone, and what they kept lies in the same kind of ground. The brush brings up the same kinds of finds in the same kinds of place, so the site tells me what to expect before I dig.""");

        this.notebookPage("desert", """
                Desert wells and pyramids are dry stone and kiln-bright glass: silt, ash and gleam. They turn up the most formula ostraca, and the readings of natron, the Wabet Basin, the drying slab, and the glaze and shard chains.""");

        this.notebookPage("ocean", """
                Ocean ruins are soaked in sap, silt, mire and bitumen. Their finds lean to formula ostraca for the dark unions: the steeping jar, the alembic and the natron bed. The rarer ones carry the cistern leads, brine, sinew and veil.""");

        this.notebookPage("trail", """
                Trail ruins are the most generous site in the field, and they are loam, sap and silt. Weathered decree tablets come up most often here, and so do the formula ostraca for quickened clay, the axioms, the kudurru, and the chains of the scribe's desk.""");

        this.notebookPage("scriptoria", """
                Buried scriptoria are rare, and they lie under the sand of the desert, the badlands and the savanna. They are a scribe's room that fell in on itself. The roof is sand, so the brush opens it from above, and a weathered pillar stands on the surface over it. Inside are the scribe's desk, the shelves and a chest. The finds lean to decrees: weathered tablets and complete decrees, and the exalted alabaster, stele and veil.""");

        this.scribePage("scribe",
                "The ground keeps a record of its own. Each ruin holds what its people held most, and the hand that digs learns it from the dust.");
    }

    @Override
    protected String entryName() {
        return "Excavation Sites";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SCRIBES_BRUSH.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
