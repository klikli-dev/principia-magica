// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

/**
 * Limits how often one player may ask a board for an order's preview: at most {@link #MAX_PER_WINDOW} asks in each window of
 * {@link #WINDOW_TICKS} ticks. A window starts with its first ask. Server side, one per open board menu.
 */
public final class PreviewLimiter {

    /**
     * The length of a window, in ticks.
     */
    public static final int WINDOW_TICKS = 20;
    /**
     * The asks a window allows.
     */
    public static final int MAX_PER_WINDOW = 6;

    private long windowStart;
    private int asks;
    private boolean started;

    /**
     * Counts an ask at the game time, if the window allows it.
     *
     * @param now the game time
     * @return true if the ask is allowed, false if the window is full
     */
    public boolean allow(long now) {
        if (!this.started || now < this.windowStart || now - this.windowStart >= WINDOW_TICKS) {
            this.started = true;
            this.windowStart = now;
            this.asks = 0;
        }

        if (this.asks >= MAX_PER_WINDOW) {
            return false;
        }

        this.asks++;
        return true;
    }
}
