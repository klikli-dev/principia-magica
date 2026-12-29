// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.client;

/**
 * When the client asks again for the snapshot of the block under the crosshair. Pure game-time arithmetic, with no Minecraft state, so the
 * timing rules can be tested as they are. A target with a snapshot is refreshed every {@link #REFRESH_TICKS} ticks, a target the server
 * answered with nothing every {@link #NOTHING_TICKS} ticks, and a request that has not been answered is repeated after
 * {@link #UNANSWERED_TICKS} ticks. A new target waits out the same minimum gap the server enforces, so the request that goes out is always
 * for the newest target.
 */
public final class WorkshopInfoTiming {

    /**
     * The ticks between two asks for a target with a snapshot.
     */
    public static final int REFRESH_TICKS = 10;

    /**
     * The ticks between two asks for a target the server answered with nothing.
     */
    public static final int NOTHING_TICKS = 40;

    /**
     * The ticks to wait for an unanswered request before repeating it.
     */
    public static final int UNANSWERED_TICKS = 10;

    /**
     * The minimum ticks between two asks, the same as the server's minimum between answers.
     */
    public static final int MIN_GAP_TICKS = 4;

    private WorkshopInfoTiming() {
    }

    /**
     * @return the ticks to wait before asking again for the same target
     */
    public static int interval(boolean answered, boolean hasSnapshot) {
        if (!answered) {
            return UNANSWERED_TICKS;
        }
        return hasSnapshot ? REFRESH_TICKS : NOTHING_TICKS;
    }

    /**
     * @return whether the same target may be asked again at {@code now}, given the last ask; a game time that went backwards counts as due
     */
    public static boolean due(long now, long lastAsk, boolean answered, boolean hasSnapshot) {
        return now < lastAsk || now - lastAsk >= interval(answered, hasSnapshot);
    }

    /**
     * @return whether a new target may be asked at {@code now}, given the last ask; a game time that went backwards counts as over the gap
     */
    public static boolean gapOver(long now, long lastAsk) {
        return lastAsk == Long.MIN_VALUE || now < lastAsk || now - lastAsk >= MIN_GAP_TICKS;
    }

    /**
     * @return whether the aimed shelf slot changed compared to the last asked slot ({@code -1} for none / non-shelf)
     */
    public static boolean slotChanged(int currentSlot, int lastSlot) {
        return currentSlot != lastSlot;
    }

    /**
     * @return whether the same target should be asked again at {@code now}: immediately after the minimum gap if the aimed shelf slot
     * changed, otherwise on the normal refresh interval
     */
    public static boolean shouldAskSameTarget(long now, long lastAsk, boolean answered, boolean hasSnapshot, int currentSlot, int lastSlot) {
        if (slotChanged(currentSlot, lastSlot)) {
            return gapOver(now, lastAsk);
        }
        return due(now, lastAsk, answered, hasSnapshot);
    }
}
