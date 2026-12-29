// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import net.minecraft.network.chat.Component;

import java.util.Locale;

/**
 * The short label of an order's state, shared by the board's queue and the crosshair HUD's first-order row, so both say the same thing for the
 * same state. The label takes the progress of a production and the missing count, the numbers the queue's row and the snapshot's first order
 * both carry.
 */
public final class OrderStateText {

    private static final String KEY = "gui.principiamagica.workshop.board.queue.";

    private OrderStateText() {
    }

    /**
     * @return the short label of an open order: a production shows its progress, "Collecting x of y" or "Crafting x of y", or what it waits
     * for, "Waiting for n items"; a returning production shows how much is still to return; other orders show the label of their state
     *
     * @param hasProgress whether the order carries production progress
     * @param collected   the collected or finished count of the progress
     * @param needed      the needed or total count of the progress
     * @param missingCount how many items the order is missing
     */
    public static Component shortLabel(OrderAccounting.State state, boolean hasProgress, int collected, int needed, int missingCount) {
        if (hasProgress && (state == OrderAccounting.State.COLLECTING || state == OrderAccounting.State.CRAFTING)) {
            String counted = state == OrderAccounting.State.CRAFTING ? KEY + "short.crafting_of" : KEY + "short.collecting_of";
            return Component.translatable(counted, collected, needed);
        }
        if (hasProgress && state == OrderAccounting.State.WAITING_INGREDIENTS) {
            return Component.translatable(KEY + "short.waiting_items", missingCount);
        }
        if (hasProgress && state == OrderAccounting.State.RETURNING) {
            return needed > 0 ? Component.translatable(KEY + "short.returning_full")
                    : Component.translatable(KEY + "short.returning", collected);
        }
        return Component.translatable(KEY + "short." + state.name().toLowerCase(Locale.ROOT));
    }
}
