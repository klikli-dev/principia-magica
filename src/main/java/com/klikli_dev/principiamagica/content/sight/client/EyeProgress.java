// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

/**
 * How long the eye has held its gaze on one target. The ring fills over {@link #READ_TICKS} ticks, and the reading completes once, on the tick
 * the ring is full. A different target starts from nothing, and so does a gaze that is lost.
 */
public final class EyeProgress {

    /**
     * Ticks the eye needs to hold its gaze, about a second.
     */
    public static final int READ_TICKS = 20;

    private Object target;
    private int ticks;
    private boolean completed;

    /**
     * Advances the gaze by one tick.
     *
     * @param target the target under the eye, compared with equals. Null if there is nothing to read there, which resets the gaze.
     * @return true on the one tick the gaze completes for the target. Once a target is complete, it stays complete until the gaze moves.
     */
    public boolean tick(Object target) {
        if (target == null) {
            this.reset();
            return false;
        }
        if (!target.equals(this.target)) {
            this.target = target;
            this.ticks = 0;
            this.completed = false;
        }
        if (this.completed) {
            return false;
        }
        this.ticks++;
        if (this.ticks >= READ_TICKS) {
            this.completed = true;
            return true;
        }
        return false;
    }

    /**
     * @return how full the ring is, from 0 to 1.
     */
    public float fraction() {
        return this.completed ? 1.0F : this.ticks / (float) READ_TICKS;
    }

    /**
     * Drops the gaze, the next target starts from nothing.
     */
    public void reset() {
        this.target = null;
        this.ticks = 0;
        this.completed = false;
    }
}
