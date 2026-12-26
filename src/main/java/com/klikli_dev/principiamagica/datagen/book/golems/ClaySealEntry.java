// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.datagen.book.golems;

import com.klikli_dev.modonomicon.api.datagen.CategoryProvider;
import com.klikli_dev.modonomicon.api.datagen.EntryBackground;
import com.klikli_dev.modonomicon.api.datagen.book.BookIconModel;
import com.klikli_dev.modonomicon.client.gui.book.theme.GuiSprite;
import com.klikli_dev.principiamagica.datagen.book.PrincipiaEntryProvider;
import com.klikli_dev.principiamagica.registry.ItemRegistry;

public class ClaySealEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "clay_seal";

    public ClaySealEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "a thin label for a container");
        this.notebookPage("notebook", "A clay seal is a thin label that sits on the side of an item container, such as a chest or a coffer. Clicking the seal works like clicking the container behind it. There are two kinds: the clay item seal sorts by a list of items, and the clay attribute seal sorts by attribute rules. Crouch and right-click a placed seal with an empty hand to edit its settings. Crouch and right-click the air, or a block no seal can go on, with a seal in hand to edit it before it is placed: the settings go onto the placed seal. A stylus click on a seal always acts on the container behind it.");
        this.craftingTab("recipe", "Clay Item Seal", "clay_seal");
        this.craftingTab("recipe_attribute", "Attribute Seal", "clay_attribute_seal_from_item_seal");
        this.craftingTab("recipe_item", "Item Seal", "clay_item_seal_from_attribute_seal");
        this.notebookPage("sorting", "On a container that a storage golem keeps as sorted, and on the chests of a crafting golem, a seal decides what the container accepts. The item seal matches the items it lists: with Invert Filter on, every item but them, and with Match item data on, the match also compares their data, such as enchantments or names. The attribute seal matches items by the rules it holds, against the attributes of its reference item. A storage golem moves items a seal does not match only to a place that fits them better, and a crafting golem never picks such a chest for them on its own. On any other container a seal is a label only, and a seal without items or rules does not sort. Either seal converts into the other with the recipes above, one for one, and the result is always a new seal with no settings.");
        this.notebookPage("keep_in_stock", "An item seal keeps items in stock on a chest that a crafting golem has linked as Deposit or as Supply and deposit. With an allow list, right-click a filled Items entry to select it. Its row shows an amount field: type the amount, or scroll the wheel over it to step by one, or by sixteen with Shift. Crafting golems fill the chest up to the amount and take only what is above it, and storage golems leave the rest too. A deny list keeps nothing in stock.");
    }

    @Override
    protected String entryName() {
        return "Clay Seals";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.CLAY_SEAL.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
