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

public class LensOfWardingEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "warding";

    public LensOfWardingEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a flare to blind, a seal to keep");
        this.notebookPage("notebook", "Solar (Blinding Flare) bursts around you, knocking back nearby mobs and blinding and heavily slowing them; your own golems and tamed pets are spared. Lunar (Seal of Ma'at) toggles a seal on the block you target, and on the other half of doors, beds, tall plants and double chests: a sealed block cannot be broken or changed by mobs, explosions, fire, pistons, other players, golems or your own lenses, and it flares when struck. Players cannot change a sealed block with a right-click either: tools, bone meal, wax, buckets offering or taking fluid, or placing into it. Doors, buttons, levers, chests, machines, composters and eating cake still work, and placing things against the outside of a sealed block is fine. Only solid, non-replaceable blocks can be sealed. If a sealed block turns into another block naturally or by a command, the seal stays on that position until it becomes air or fluid. The owner can unseal it for no light cost; only creative mode can force a break, which clears the seal.");
        this.notebookPage("seal", "Sealing costs 2 Lunar light per block actually sealed, scaled by the collet with a minimum of 1 light per block: a door or double chest costs 4 with a brass collet. Unsealing your own seal costs nothing. Another caster's seal refuses you unless you are in creative mode. Toggling a seal has a short cooldown and respects build permissions and spawn protection.");
        this.notebookPage("meridian", "Cut on the Meridian Dais from a Blank Lens using a Shard+Silt ray with Obsidian and Brass Ingot (150 Ka).");
    }

    @Override
    protected String entryName() {
        return "Lens of Warding";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.LENS_OF_WARDING.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
