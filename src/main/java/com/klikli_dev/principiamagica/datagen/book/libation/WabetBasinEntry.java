// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.libation;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.api.datagen.book.page.BookCraftingRecipePageModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class WabetBasinEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "wabet_basin";

    public WabetBasinEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.notebookPage("notebook", """
                The Wabet is the pure place, the open court where offerings lie in the sun. In the basin, the first two neighbouring primals that can unite become their light compound. Then 20 percent dissipates.""");

        this.recipeTab("recipe", "Wabet Basin", BookCraftingRecipePageModel.create()
                .withRecipeId1(PrincipiaMagica.loc("wabet_basin")));

        this.notebookPage("light", """
                The basin needs light 9 or more, and it works faster the brighter the light, at full speed at light 15.
                \\
                \\
                Silt² · Ash becomes Silt · Shard in light. The first pair that can unite is the Silt and the Ash at the join, and they make Shard. The Silt that was in front stays.""");

        this.scribePage("scribe",
                "Set the offering in the open court, and let the sun reach it. What is bound there unites by the light.");
    }

    @Override
    protected String entryName() {
        return "Wabet Basin";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.DEFAULT;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.WABET_BASIN.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
