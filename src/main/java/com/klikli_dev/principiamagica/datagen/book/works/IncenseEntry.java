// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.works;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class IncenseEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "incense";

    public IncenseEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "sweet smoke for the living and the growing");
        this.notebookPage("notebook", "incense cones imbued with Myrrh, burned in a censer, help crops grow and heal those nearby");
        this.craftingTab("recipe_cone", "Incense Cone", "incense_cone");
        this.imbuingTab("recipe_myrrh", "Myrrh Incense Cone", "imbuing/myrrh_incense_cone", ItemRegistry.MYRRH_INCENSE_CONE.get());
        this.craftingTab("recipe_censer", "Censer", "censer");
        this.stage("censer", s -> s
                .title("Smoke in the workshop")
                .description("Craft a censer")
                .craft(ItemRegistry.CENSER.get()));
        this.notebookPage("burning", "placing a cone in the censer, burn time, radius, comparator; a plain cone also burns, without modifiers");
        this.notebookPage("modifiers", "Sap -> stronger growth, Gleam -> wider radius, Silt -> longer burn, Ash -> stronger healing");
    }

    @Override
    protected String entryName() {
        return "Myrrh Incense";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.MYRRH_INCENSE_CONE.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
