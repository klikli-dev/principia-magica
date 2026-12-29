// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * What the player has open on the order board's screen, kept across rebuilds: the tab, the search, the craftable selected, the amount typed for
 * it, and the scroll of each list. Client side only; the screen is rebuilt whenever the server sends a new snapshot, and this survives it.
 */
final class OrderBoardUi {

    /**
     * The tabs, in the rail's order.
     */
    static final int CRAFT = 0;
    static final int STOCK = 1;
    static final int SETTINGS = 2;
    static final int TAB_COUNT = 3;

    /**
     * The largest amount an order may ask for, the server's own maximum, so the screen and the server agree.
     */
    static final int MAX_AMOUNT = Order.MAX_AMOUNT;
    /**
     * The smallest amount of an order: an empty or zero amount field takes it.
     */
    static final int MIN_AMOUNT = 1;

    int tab = CRAFT;
    String search = "";
    /**
     * The craftable selected on the Craft tab, one stack of the item with its components, or null for none.
     */
    @Nullable ItemStack selected;
    int amount = 1;
    int craftScroll;
    int queueScroll;
    int stockScroll;
    /**
     * Whether the Stock tab's add-target picker is open.
     */
    boolean stockPickerOpen;
    /**
     * Search text in the Stock tab's add-target picker.
     */
    String stockSearch = "";
    /**
     * Item selected in the Stock tab's add-target picker, or null.
     */
    @Nullable ItemStack stockSelected;
    /**
     * Target amount in the Stock tab's add-target picker.
     */
    int stockAddAmount = 16;
    /**
     * Scroll position (in rows) of the Stock tab's add-target picker grid.
     */
    int stockPickerScroll;
    /**
     * The scroll of the ingredient preview, in rows, reset when another craftable is selected.
     */
    int previewScroll;
    /**
     * Whether the Craft tab shows the tree of the selected craftable's plan instead of the grid, and the tree's scroll.
     */
    boolean planOpen;
    int planScroll;
    /**
     * Whether the next order goes to the player who places it, rather than to the delivery place. Kept for the client session: a new screen starts
     * with the last choice made, see {@link #setToPlayer}.
     */
    boolean toPlayer = sessionToPlayer;

    /** The last choice of "Bring it to me" made on this client, for the rest of the session. */
    private static boolean sessionToPlayer;

    /**
     * Sets whether the next order goes to the player, and remembers the choice for the rest of the client session.
     *
     * @param value the new choice
     */
    void setToPlayer(boolean value) {
        this.toPlayer = value;
        sessionToPlayer = value;
    }
    /** The scroll of the Settings tab's machine list. */
    int machinesScroll;
    /**
     * The machine the list opened, by its position, or null while the list is shown. The machine's view replaces the list.
     */
    @Nullable BlockPos machine;
    /**
     * Whether the machine's batch clear was asked for, so the next click on the clear button confirms it.
     */
    boolean clearAsk;

    /**
     * Selects the tab, clamped to the tabs there are.
     */
    void selectTab(int index) {
        this.tab = Math.max(0, Math.min(index, TAB_COUNT - 1));
    }
}
