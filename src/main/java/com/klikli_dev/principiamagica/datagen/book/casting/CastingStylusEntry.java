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

public class CastingStylusEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "casting_stylus";

    public CastingStylusEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "two skies bound to one reed");
        this.notebookPage("notebook", "The Casting Stylus is an upgradeable tool that casts Cut Lenses, powered by two separate tanks of Solar and Lunar light. Craft the starter stylus in a crafting grid from a Copper Stylus, a Brass Collet and a Pitch-Wrapped Grip; the copper stylus is consumed into the new tool.");
        this.notebookPage("modes", "The stylus casts in Solar or Lunar mode, and each mode draws only from its own tank; the active mode also decides which half of a lens's power is used. Switch modes with Shift+Left-Click while holding the stylus, or bind the Casting Stylus Mode Key in Controls.");
        this.notebookPage("controls", "While holding the stylus, hold the Lens Key (default R) and scroll to cycle the available lenses; the equipped lens appears on the stylus tooltip. Right-click casts the active lens (hold use for channeled lenses), and Shift+Right-Click uses the lens's contextual action, siphons a lamp's light buffer, or sips from a libation container. A filled pure Clay Phial recharges the stylus when clicked onto it in the inventory.");
        this.stage("stylus", s -> s
                .title("A reed for two skies")
                .description("Craft a Casting Stylus")
                .craft(ItemRegistry.CASTING_STYLUS.get()));
    }

    @Override
    protected String entryName() {
        return "Casting Stylus";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.STAR_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.CASTING_STYLUS.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
