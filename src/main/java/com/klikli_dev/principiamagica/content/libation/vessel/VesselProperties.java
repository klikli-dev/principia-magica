// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.LiquidArea;

/**
 * Configuration of a vessel: the area of the liquid it shows and the operation it runs once per pass.
 * A vessel is its block and block entity type plus these properties.
 *
 * @param liquid        the area of the liquid in the vessel, which the renderer draws.
 * @param operation     the operation of a pass, {@link Operation#NONE} for plain storage.
 * @param timeFactor    the multiplier of the pass time, see {@link VesselBlockEntity#passTime}.
 * @param lightDriven   whether the pass speed follows the light above the vessel, and needs {@link #MIN_LIGHT} to run at all.
 */
public record VesselProperties(LiquidArea liquid, Operation operation, int timeFactor, boolean lightDriven) {

    /**
     * The light level at which a light driven pass runs at all. Its speed is {@code light / FULL_LIGHT}.
     */
    public static final int MIN_LIGHT = 9;
    public static final int FULL_LIGHT = 15;

    /**
     * The operations a vessel runs during a pass.
     */
    public enum Operation {
        NONE,
        UNION_LIGHT,
        UNION_DARK,
        DISTILLATION,
        PURIFICATION
    }

    public static final VesselProperties WABET_BASIN = new VesselProperties(
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 3.0F, 11.5F, VesselLimits.T1.maxVolume()),
            Operation.UNION_LIGHT, 1, true);

    public static final VesselProperties STEEPING_JAR = new VesselProperties(
            new LiquidArea(5.0F, 11.0F, 5.0F, 11.0F, 2.0F, 13.5F, VesselLimits.T1.maxVolume()),
            Operation.UNION_DARK, 2, false);

    public static final VesselProperties ALEMBIC = new VesselProperties(
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 3.0F, 8.5F, VesselLimits.T1.maxVolume()),
            Operation.DISTILLATION, 1, false);

    public static final VesselProperties NATRON_BED = new VesselProperties(
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 1.0F, 6.5F, VesselLimits.T1.maxVolume()),
            Operation.PURIFICATION, 1, false);

    public static final VesselProperties STORAGE_JAR = new VesselProperties(
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 3.0F, 13.5F, VesselLimits.T1.maxVolume()),
            Operation.NONE, 1, false);
}
