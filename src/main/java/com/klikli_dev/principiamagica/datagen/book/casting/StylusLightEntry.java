// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.casting;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class StylusLightEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "stylus_light";

    public StylusLightEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "light returns to the patient hand");
        this.notebookPage("sky", "A Casting Stylus held in either hand draws solar light in daylight or lunar light at night from open sky, gaining 2 light per second multiplied by its shaft's sky recharge multiplier.");
        this.notebookPage("phials", "In your inventory, click a filled Clay Phial onto the Casting Stylus (or the stylus onto the phial) to empty a pure single-principle phial into its matching tank; only a single-link libation can recharge the stylus, and whatever does not fit stays in the phial. The grip's phial bonus scales the light gained.");
        this.notebookPage("sipping", "Shift+Right-Click a libation container within reach to sip from a pure single-principle libation, drawing up to 25 Ka per tick from it and turning it into light for the matching tank while you keep using the stylus. Sipping channels from vessels and similar containers until the tank is full or the libation is spent.");
        this.notebookPage("lamps", "Shift+Right-Click a Sunfire Lamp for Solar light or a Moonveil Lamp for Lunar light to draw from its stored light buffer: 100 light at once, then up to 40 per tick while you hold use within reach. Right-click with a lens equipped still casts that lens. A Gilded Grip instead charges any Casting Stylus in your inventory from the nearest charged lamp of each mode within 16 blocks, drawing up to 25 light every quarter second per mode.");
        this.notebookPage("principles", "Solar-light principles are Gleam, Sap, Loam, Shard, Myrrh, Glaze, Alabaster, Faience, Kyphi and Stele; Lunar-light principles are Silt, Ash, Mire, Bitumen, Unguent, Kohl, Marrow, Sinew, Brine and Veil. Mixed chains or multi-link libations cannot recharge the stylus.");
    }

    @Override
    protected String entryName() {
        return "Stylus Light";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.CIRCLE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.SUNFIRE_LAMP.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
