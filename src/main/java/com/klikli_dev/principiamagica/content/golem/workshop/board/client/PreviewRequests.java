// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * When the order board asks the server for the preview of the selected craftable. A change of the item or the amount waits {@link #DEBOUNCE_TICKS}
 * ticks, so typing does not ask for every digit; while the same item and amount stay selected, the preview is asked again only every
 * {@link #REFRESH_TICKS} ticks, so the counts stay current without asking every tick. Client side only.
 */
public final class PreviewRequests {

    /**
     * The ticks a change waits before the preview is asked for.
     */
    public static final int DEBOUNCE_TICKS = 5;
    /**
     * The ticks between two asks for the same item and amount, while the board is open.
     */
    public static final int REFRESH_TICKS = 60;

    /**
     * One ask: the item, a stack of one, and the amount.
     *
     * @param item   the item to ask about
     * @param amount the amount to ask about
     */
    public record Ask(ItemStack item, int amount) {
    }

    private ItemStack item = ItemStack.EMPTY;
    private int amount;
    private long dueAt = -1;
    private long sentAt = -1;

    /**
     * Records what the board shows now. A change of the item or the amount restarts the debounce; the same item and amount change nothing.
     *
     * @param wanted the selected item, or empty for none
     * @param amount the amount the order asks for
     * @param ticks  the client's tick count
     */
    public void want(ItemStack wanted, int amount, long ticks) {
        if (wanted.isEmpty()) {
            // Forget the last ask entirely, so wanting the same item again counts as a change and is asked for afresh.
            this.item = ItemStack.EMPTY;
            this.amount = 0;
            this.dueAt = -1;
            this.sentAt = -1;
            return;
        }

        if (!ItemStack.isSameItemSameComponents(wanted, this.item) || amount != this.amount) {
            this.item = wanted.copyWithCount(1);
            this.amount = amount;
            this.dueAt = ticks + DEBOUNCE_TICKS;
        }
    }

    /**
     * Asks for the preview when a debounce is over, or when the last ask is old enough to refresh.
     *
     * @param ticks the client's tick count
     * @return the ask to send now, or null for none
     */
    public @Nullable Ask due(long ticks) {
        if (this.item.isEmpty()) {
            return null;
        }

        boolean debounced = this.dueAt >= 0 && ticks >= this.dueAt;
        boolean refresh = this.dueAt < 0 && this.sentAt >= 0 && ticks - this.sentAt >= REFRESH_TICKS;
        if (!debounced && !refresh) {
            return null;
        }

        this.dueAt = -1;
        this.sentAt = ticks;
        return new Ask(this.item, this.amount);
    }
}
