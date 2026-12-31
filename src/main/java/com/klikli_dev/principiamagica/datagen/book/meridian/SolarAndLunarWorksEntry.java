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

public class SolarAndLunarWorksEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "solar_and_lunar_works";

    public SolarAndLunarWorksEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "two skies, one craft");
        this.notebookPage("notebook", "Most Meridian recipes accept either Sunlight or Moonlight. Sunlight carries stronger intensity and favors Light-polarity chains, whereas Moonlight offers gentler Isfet and favors Dark-polarity chains with a Ka discount.");
        this.notebookPage("exclusive", "A few works demand a specific sky: the Sunfire Lamp is forged solely under Sunlight, while its counterpart the Moonveil Lamp is forged solely under Moonlight.");
    }

    @Override
    protected String entryName() {
        return "Solar & Lunar Works";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.MOONVEIL_LAMP.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
