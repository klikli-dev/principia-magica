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
        this.notebookPage("setup", "Set a workshop up in this order: connect the golems, fill and link the tablet shelves, then order. Place the board on a wall. Hold a Stylus, click a golem you own, then click the board: the golem joins the board's workshop. Only the golems' owner connects the golems and links containers.");
        this.notebookPage("links", "With the Stylus still in hand, click a container that the golems should use, and the container is linked. Click it again to unlink it. Clicking a linked container changes its role: sorted for the containers that keep items, catch-all for the ingredients, and supply or deposit for the older storage. The linked parts glow while the Stylus is held and the workshop is selected, with a thin line of light to the board.");
        this.notebookPage("shelves", "Recipe tablets on a tablet shelf teach the whole workshop. Each golem of the workshop can craft what a shelf's tablet makes, when its own tablet does not. Link a shelf with the Stylus, as a container, so the workshop knows it. Shelves with tablets take the tablets' recipes into account, and a shelf that is not loaded is left out until it is.");
        this.notebookPage("open", "Right-click the board to open it. Anyone who can use blocks may order and use the board. Only the owner of the workshop changes its settings: the delivery place and the priority.");
        this.notebookPage("craft", "The Craft tab lists what the workshop makes, favourites first, each with the stock the workshop counts. Search the grid, click an item, type the amount or scroll it, and press Order. The stock is only counted while the board is open, and a container that is not loaded shows as not reachable. Missing ingredients do not stop an order: it waits until the golems have them.");
        this.notebookPage("orders", "The Orders tab lists the open orders in priority order, each with what it is doing. A row that waits says why, and its tooltip lists the missing items. Move an order to the top, so the golems take it first, or cancel it. Finished orders are listed below the open ones.");
        this.notebookPage("standing", "The Standing tab lists the keep-in-stock targets set on the seals, with the stock each container holds. Type a new target in its field. A container that is not loaded shows as not reachable, and its target cannot change until it is.");
        this.notebookPage("settings", "The Settings tab sets where the orders are delivered: automatic, which follows the storage rules, or one of the containers linked to the workshop. It also sets whether the orders come before the stock targets. It shows the golems loaded, the shelves and the linked containers.");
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
