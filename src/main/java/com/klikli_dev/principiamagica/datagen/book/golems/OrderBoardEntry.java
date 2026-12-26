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

public class OrderBoardEntry extends PrincipiaEntryProvider {

    public static final String ENTRY_ID = "order_board";

    public OrderBoardEntry(CategoryProvider parent) {
        super(parent);
    }

    @Override
    protected void generatePages() {
        this.scribePage("scribe", "the workshop's orders");
        this.notebookPage("setup", "Connect the golems to the board first. Place the board where you can stand in front of it: it faces you when you place it. With a Stylus, click a crafting golem you own to select it, then click the board. The golem's group joins the board's workshop. Only crafting golems can join, and only the owner can do this.");
        this.notebookPage("links", "With a golem you own selected on the Stylus, click a container to link it for that golem. Each further click sets the next role: Supply, then Deposit, then Supply and deposit. One more click unlinks it. The golems take ingredients from supply chests and put what they make into deposit chests. A seal decides what its chest accepts.");
        this.notebookPage("shelves", "Recipe tablets on a linked tablet shelf teach the whole workshop. Each golem can craft what a shelf's tablet makes, when its own tablet does not. A shelf that is not loaded is left out until it loads again. To link a shelf or another part without a golem, right-click the board with the Stylus to select its workshop, then click the part.");
        this.notebookPage("open", "Right-click the board with an empty hand to open it. Anyone who can use blocks may order from it. Only the workshop's owner changes the delivery place and the priority.");
        this.notebookPage("craft", "The Craft tab lists what the workshop makes, favourites first. Search the grid, click an item, type the amount, and press Order. The stock is counted only while the board is open. A missing ingredient does not stop an order: it waits until the golems have it.");
        this.notebookPage("orders", "The Orders tab lists the open orders in priority order. A waiting order's tooltip lists the items it is missing. Move an order to the top so the golems take it first, or cancel it. Finished orders are listed below the open ones.");
        this.notebookPage("standing", "The Standing tab lists the keep-in-stock targets set on seals. Type a new target in its field and press Enter. Only the workshop's owner can change a target. A container that is not loaded cannot be changed until it loads again.");
        this.notebookPage("settings", "The Settings tab sets where orders are delivered: automatic, or one linked container. It also sets whether orders come before the stock targets. Only the owner changes these. The tab shows the golems loaded, the shelves and the linked containers.");
        this.notebookPage("portable", "A Portable Order Board is the board in your hand. Right-click the board with it to bind it to that board, then use it in the air to open the board's screen from anywhere in the same dimension, as long as you carry it. A bound board that is gone, or whose workshop is gone, unbinds it.");
        this.notebookPage("bring", "Bring it to me is switched on and off in the Craft tab. When it is on, a finished order goes to you instead of the delivery place. An idle golem of the workshop brings the whole order. Within a golem's walk, the golem carries the items itself. Farther away, a courier double stands beside you and hands the items over, while the golem stays hidden. A far courier only starts while you stand still, and gives up after three tries. A golem that is crafting finishes its run first.");
        this.notebookPage("bring_wait", "When nobody can bring an order, its items wait for you. If the workshop has a pickup chest with room, they go there. If it has none, or the chest is full, they wait for you at an order board: open it and press Take in the Orders tab. A workshop that sleeps, because its board is not loaded, sends no courier. The board tells you when a courier is on the way, and when items wait for you.");
    }

    @Override
    protected String entryName() {
        return "Order Board";
    }

    @Override
    protected GuiSprite entryBackground() {
        return EntryBackground.SQUARE_GOLD;
    }

    @Override
    protected BookIconModel entryIcon() {
        return BookIconModel.create(ItemRegistry.ORDER_BOARD.get());
    }

    @Override
    protected String entryId() {
        return ENTRY_ID;
    }
}
