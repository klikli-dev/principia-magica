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
        this.notebookPage("notebook", "Charcoal and honeycomb craft 4 plain incense cones; a cone imbued with the exact Myrrh chain (100 Ka) becomes a myrrh cone. Burn a cone in a censer, a fired clay body on brass feet: crops nearby grow faster and players nearby regenerate.");
        this.craftingTab("recipe_cone", "Incense Cone", "incense_cone");
        this.imbuingTab("recipe_myrrh", "Myrrh Incense Cone", "imbuing/myrrh_incense_cone", ItemRegistry.MYRRH_INCENSE_CONE.get());
        this.craftingTab("recipe_censer", "Censer", "censer");
        this.stage("censer", s -> s
                .title("Smoke in the workshop")
                .description("Craft a censer")
                .craft(ItemRegistry.CENSER.get()));
        this.notebookPage("burning", "Right-click the censer with one cone (plain or myrrh) to light it; it burns 2400 ticks (2 minutes) over radius 4: every 40 ticks a few crops grow one stage and every 20 ticks players get Regeneration I refreshed for 3 seconds, Regeneration II with two Sap. A comparator reads 15 while burning, 0 else. Empty-hand use douses it and takes the cone back with the time it has left: a doused cone lit again only burns what is left, and a cone that burns out is used up. Shift-click the censer to show its range for a few seconds.");
        this.notebookPage("variants", "Myrrh chain plus Sap, Gleam, Silt or Ash, once or twice, makes cone variants that burn with extra effects in the censer; a plain cone burns with none of them.");
        this.notebookPage("sap", "Myrrh chain plus Sap: stronger crop growth and healing. Crops get 4 growth attempts with one Sap link and 5 with two instead of 3 every 40 ticks. With two Sap links the players nearby get Regeneration II instead of I.");
        this.imbuingTab("recipe_sap", "Myrrh Incense Cone", "imbuing/myrrh_incense_cone_sap", "imbuing/myrrh_incense_cone_sap_2", ItemRegistry.MYRRH_INCENSE_CONE.get());
        this.notebookPage("gleam", "Myrrh chain plus Gleam: wider radius, 5 blocks with one Gleam link and 6 with two instead of 4.");
        this.imbuingTab("recipe_gleam", "Myrrh Incense Cone", "imbuing/myrrh_incense_cone_gleam", "imbuing/myrrh_incense_cone_gleam_2", ItemRegistry.MYRRH_INCENSE_CONE.get());
        this.notebookPage("silt", "Myrrh chain plus Silt: longer burn, 50% more per Silt link, 3600 ticks with one and 4800 with two instead of 2400.");
        this.imbuingTab("recipe_silt", "Myrrh Incense Cone", "imbuing/myrrh_incense_cone_silt", "imbuing/myrrh_incense_cone_silt_2", ItemRegistry.MYRRH_INCENSE_CONE.get());
        this.notebookPage("ash", "Myrrh chain plus Ash: the harmful effects of players nearby run out twice as fast with one Ash link and three times as fast with two. Every 20 ticks each Ash link removes 20 more ticks from the effect, on top of its normal count down; the healing does not change. Several censers do not stack: the strongest Ash in range counts.");
        this.imbuingTab("recipe_ash", "Myrrh Incense Cone", "imbuing/myrrh_incense_cone_ash", "imbuing/myrrh_incense_cone_ash_2", ItemRegistry.MYRRH_INCENSE_CONE.get());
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
