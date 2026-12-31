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
        this.notebookPage("setup", "Place the board where you can stand in front of it: it faces you when you place it. The board owns its workshop's linked containers and parts. With a Stylus, click a crafting golem you own to select it, then click the board to connect it. Each golem joins individually, and its own chest and workstation links are discarded; carried items are kept, and any running machine batch is released, its items staying in the machine. Leaving a board leaves the golem with no chests. Breaking the board saves its links on the dropped item so you can restore valid ones in range when placing it again; golems must be linked again.");
        this.notebookPage("links", "Right-click the board with the Stylus to select its workshop (or select one of its golems), then click a container to link it to the board. The first click links it as Supply and deposit: the golems take ingredients from it and put what they make into it. Further clicks set Supply, then Deposit, and one more unlinks it. They never take from a deposit chest: link a chest as Supply and deposit if they should use what is in it. A seal decides what its chest accepts.");
        this.notebookPage("shelves", "Recipe tablets on a linked tablet shelf or held by any crafting golem on the board teach the whole workshop. Every golem shares the same recipe pool; shelf tablets are checked first, then golem tablets in join order. An unloaded shelf or golem is left out until it loads. To link a shelf, an archive index or any block of its formed wall, a work mat or a scribal orrery without a golem, select the workshop with the Stylus and click the part.");
        this.notebookPage("library", "The clay slate library is a linked scribal orrery with water clocks and astrolabe rings placed around it. On its own it gives one parallel order and a plan depth of three. Only the strongest linked orrery counts, never their sum.");
        this.notebookPage("clocks", "Water clocks add parallel orders, and astrolabe rings add plan depth. Each active order is shown on one clock, which rises with its progress and lights while it runs. A clock or ring mirrored through the orrery's vertical axis at the same height as another adds one more of its kind. Research caps the depth. Losing a linked orrery, clock or ring never cancels running orders; it only stops new ones from starting.");
        this.notebookPage("ghosts", "Hold a water clock or ring near an orrery to see translucent ghost spots for free positions, with gold ghosts marking the mirror of an unpaired one. Right-click a ghost to place it facing the orrery: clocks stand on a sturdy floor, rings may hang in mid-air. The crosshair line says what it would add. A free ring ghost appears in empty air; sneak and scroll moves it and it faces you.");
        this.notebookPage("open", "Right-click the board with an empty hand to open it. Anyone who can use blocks may order from it. Only the workshop's owner changes the delivery place and the priority.");
        this.notebookPage("craft", "The Craft tab lists what the workshop makes, favourites first. Search the grid, click an item, type the amount, and press Order. The board shows what the golems need for it and marks what is missing. A missing ingredient does not stop an order: it waits until the golems have it. The stock is counted only while the board is open.");
        this.notebookPage("orders", "While no item is selected, the Craft tab lists the open orders below the grid, in priority order. A waiting order's tooltip lists the items it is missing. Move an order to the top so the golems take it first, or cancel it. A finished order leaves the list.");
        this.notebookPage("stock", "The Stock tab manages keep-in-stock totals for the whole workshop across all linked containers. Click the add button to pick an item the workshop can make and set an amount. Edit an amount directly in its row, or click the remove button (or set it to 0). Only the workshop's owner can change targets. While part of the workshop's storage is unloaded, targets pause so golems never overproduce.");
        this.notebookPage("settings", "The Settings tab sets where finished orders go: automatic, or one linked container. The pickup chest holds items that wait for a player. A switch sets whether golems do orders or stock first. Move recipes to shelf moves recipe tablets from loaded crafting golems onto free slots of loaded linked shelves, skipping duplicates already on a shelf. Below, the tab lists the workshop's machines; click a machine's row to see its state and sides or clear its batch. Only the owner changes the settings.");
        this.notebookPage("settings_pick", "Click the pick button beside the delivery or pickup row to close the board and choose a glowing chest in the world, even from afar or through blocks. Sneak and right-click sets it back to automatic, and Escape cancels. While you hold a Stylus with the workshop or one of its crafting golems selected, the whole workshop is highlighted: the board, its parts, containers with their role, delivery and pickup icons, machine face marks, and amber rings under member golems. Looking at a workshop block shows its state under the crosshair, and a setting shows the same information in Jade.");
        this.notebookPage("portable", "A Portable Order Board is the board in your hand. Right-click the board with it to bind it to that board, then use it in the air to open the board's screen from anywhere in the same dimension, as long as you carry it. A bound board that is gone, or whose workshop is gone, unbinds it.");
        this.notebookPage("bring", "The delivery switch in the Craft tab chooses between the delivery chest and bringing the order to you. When set to bring it to you, a finished order goes to you instead of the delivery place. An idle golem of the workshop brings the whole order. Within a golem's walk, the golem carries the items itself. Farther away, a courier double stands beside you and hands the items over, while the golem stays hidden. A far courier only starts while you stand still, and gives up after three tries. A golem that is crafting finishes its run first.");
        this.notebookPage("bring_wait", "When nobody can bring an order, its items wait for you. If the workshop has a pickup chest with room, they go there. If it has none, or the chest is full, they wait for you at an order board: open it and click the take icon button on the Craft tab. A workshop that sleeps, because its board is not loaded, sends no courier. The board tells you when a courier is on the way, and when items wait for you.");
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
