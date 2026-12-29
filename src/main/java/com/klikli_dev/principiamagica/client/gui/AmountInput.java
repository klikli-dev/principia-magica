// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.gui;

/**
 * An amount field whose typed text is committed later than the typing: see {@link AmountField}. A screen commits every such field before a
 * click elsewhere, when it closes, and when its tab changes, so that a button, a tab or the close acts on the amount the field shows.
 */
public interface AmountInput {

    /**
     * Commits the typed text now. An empty text takes the minimum, a number is clamped to the range, and the field shows the amount it committed.
     */
    void commitPending();

    /**
     * Runs the pause of the typing, once per client tick: a typed text that has not changed for a while is committed by itself, if it is an
     * amount in range.
     *
     * @param ticks the client's tick count
     */
    void tick(long ticks);
}
