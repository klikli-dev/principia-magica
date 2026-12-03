// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lift;

/**
 * What a fire lift is doing, computed by the server and synced with the block entity, so the clients show it without looking at the
 * column or the neighbours. The order is the order the lift checks in its tick.
 */
public enum LiftStatus {
    /**
     * The tank holds no libation.
     */
    EMPTY,
    /**
     * A redstone signal pauses the lift.
     */
    PAUSED,
    /**
     * There is no fuel and the last burn is used up.
     */
    NO_FUEL,
    /**
     * No outlet of the column takes libation: there is none, or every one loops back into the lift.
     */
    NO_OUTLET,
    /**
     * The lift moves libation into its outlets.
     */
    LIFTING;

    private static final LiftStatus[] VALUES = values();

    /**
     * @return the status with the ordinal, or {@link #EMPTY} for an unknown ordinal.
     */
    public static LiftStatus ofOrdinal(int ordinal) {
        return ordinal >= 0 && ordinal < VALUES.length ? VALUES[ordinal] : EMPTY;
    }
}
