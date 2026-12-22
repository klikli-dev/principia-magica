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

public class GlazedLampEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "glazed_lamp";

    public GlazedLampEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a small sun for the workshop");
        this.notebookPage("notebook", "A clay lamp imbued with the exact Glaze chain (100 Ka) becomes a glazed lamp: placed, it is lit and burns without fuel at light 14, as bright as a torch. Right-click it with an empty hand to switch it off and on again. Unlit, it gives no light and none of its effects. Needs a fired clay lamp (see the tabs) and a Glaze libation in the Imbuing Trough.");
        this.craftingTab("recipe_unfired", "Unfired Clay Lamp", "unfired_clay_lamp");
        this.recipesTab("recipe_firing", "Firing the Clay Lamp", ItemRegistry.CLAY_LAMP.get(),
                "smelting/clay_lamp", "campfire/clay_lamp");
        this.imbuingTab("recipe", "Glazed Lamp", "imbuing/glazed_lamp", ItemRegistry.GLAZED_LAMP.get());
        this.stage("lamp", s -> s
                .title("A lamp that needs no oil")
                .description("Obtain a glazed lamp")
                .obtain(ItemRegistry.GLAZED_LAMP.get()));
        this.notebookPage("variants", "Glaze chain plus Gleam or Ash, once or twice, makes lamp variants instead of the base lamp: Gleam makes a Warding Lamp and two Gleam a Greater Warding Lamp, Ash makes a Kiln Lamp and two Ash a Greater Kiln Lamp. The extra principles stay in the lamp when it is broken and picked up.");
        this.notebookPage("gleam", "Glaze chain plus Gleam makes a Warding Lamp: while lit, it pushes hostile mobs away within 8 blocks. With two Gleam, the Greater Warding Lamp pushes them away within 10 blocks. Bosses and the warden do not move, and projectiles are not pushed.");
        // The tab shows the single and the doubled lamp, so its title names the family, not one of the two
        this.imbuingTab("recipe_gleam", "Warding Lamps", "imbuing/glazed_lamp_gleam", "imbuing/glazed_lamp_gleam_2", ItemRegistry.GLAZED_LAMP.get());
        this.notebookPage("ash", "Glaze chain plus Ash makes a Kiln Lamp: while lit, it speeds up the alchemy within 4 blocks by 25% per Ash link, up to twice as fast. Two Ash make a Greater Kiln Lamp, with twice the boost of a Kiln Lamp. It applies to the drying slab, libation slab, wabet basin, steeping jar, natron bed, alembic and imbuing trough. Machines that need light still need it.");
        this.imbuingTab("recipe_ash", "Kiln Lamps", "imbuing/glazed_lamp_ash", "imbuing/glazed_lamp_ash_2", ItemRegistry.GLAZED_LAMP.get());
    }

    @Override
    protected String entryName() {
        return "Glazed Lamp";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.GLAZED_LAMP.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
