// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.chain.Technique;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.LiquidArea;

import java.util.List;

/**
 * Configuration of a vessel: the area of the liquid it shows, the operation it runs once per pass, the techniques it can run and the
 * limits of the libation it holds. A vessel is its block and block entity type plus these properties.
 *
 * @param liquid        the area of the liquid in the vessel, which the renderer draws.
 * @param operation     the operation of a pass, {@link Operation#NONE} for plain storage.
 * @param timeFactor    the multiplier of the pass time, see {@link VesselBlockEntity#passTime}.
 * @param lightDriven   whether the pass speed follows the light above the vessel, and needs {@link #MIN_LIGHT} to run at all.
 * @param techniques    the techniques the vessel cycles through, the first one is the default. {@link Technique#STANDARD} is always first.
 * @param limits        the limits of the libation the vessel holds. Its maximum volume is the capacity of the vessel.
 */
public record VesselProperties(LiquidArea liquid, Operation operation, int timeFactor, boolean lightDriven, List<Technique> techniques,
                               VesselLimits limits) {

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

    /**
     * The techniques of a union vessel: the standard union, the directed union with a filter and the balanced union with a byproduct.
     */
    private static final List<Technique> UNION_TECHNIQUES = List.of(Technique.STANDARD, Technique.DIRECTED, Technique.BALANCED);

    public static final VesselProperties WABET_BASIN = new VesselProperties(
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 3.0F, 11.5F, VesselLimits.T1.maxVolume()),
            Operation.UNION_LIGHT, 1, true, UNION_TECHNIQUES, VesselLimits.T1);

    public static final VesselProperties STEEPING_JAR = new VesselProperties(
            new LiquidArea(5.0F, 11.0F, 5.0F, 11.0F, 2.0F, 13.5F, VesselLimits.T1.maxVolume()),
            Operation.UNION_DARK, 2, false, UNION_TECHNIQUES, VesselLimits.T1);

    public static final VesselProperties ALEMBIC = new VesselProperties(
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 3.0F, 8.5F, VesselLimits.T1.maxVolume()),
            Operation.DISTILLATION, 1, false, List.of(Technique.STANDARD, Technique.REVERSE), VesselLimits.T1);

    public static final VesselProperties NATRON_BED = new VesselProperties(
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 1.0F, 6.5F, VesselLimits.T1.maxVolume()),
            Operation.PURIFICATION, 1, false, List.of(Technique.STANDARD), VesselLimits.T1);

    public static final VesselProperties STORAGE_JAR = new VesselProperties(
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 3.0F, 13.5F, VesselLimits.T1.maxVolume()),
            Operation.NONE, 1, false, List.of(Technique.STANDARD), VesselLimits.T1);

    public static final VesselProperties DREGS_JAR = new VesselProperties(
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 2.0F, 10.5F, VesselLimits.T1.maxVolume()),
            Operation.NONE, 1, false, List.of(Technique.STANDARD), VesselLimits.T1);

    /**
     * The Nemset Jar is a pool: it holds one identical chain, up to its capacity, and runs no pass. Libation drains out of it through an
     * open spout, a tap or a pipe like out of any vessel.
     */
    public static final VesselProperties NEMSET_JAR = new VesselProperties(
            // Pixels: the surface stays 2 px below the top of the model (y 14), and 3 px above the old minimum
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 6.0F, 12.0F, VesselLimits.T1.maxVolume()),
            Operation.NONE, 1, false, List.of(Technique.STANDARD), VesselLimits.T1);

    /**
     * The Lotus Vase is the base of the Sema Table's joins, a pool of one identical chain up to {@link VesselLimits#VASE}.
     */
    public static final VesselProperties LOTUS_VASE = new VesselProperties(
            // Pixels: the bowl is open 3..13 from its floor (y 5) up to the rim (y 12)
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 5.0F, 11.5F, VesselLimits.VASE.maxVolume()),
            Operation.NONE, 1, false, List.of(Technique.STANDARD), VesselLimits.VASE);

    /**
     * The Papyrus Vase is the addition of the Sema Table's joins, a pool of one identical chain up to {@link VesselLimits#VASE}.
     */
    public static final VesselProperties PAPYRUS_VASE = new VesselProperties(
            // Pixels: the column is open 4..12 from its floor (y 2) up through the umbel (y 16)
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 2.0F, 15.0F, VesselLimits.VASE.maxVolume()),
            Operation.NONE, 1, false, List.of(Technique.STANDARD), VesselLimits.VASE);

    /**
     * The Sema Table holds the output of its joins, see the Sema Table block entity. It takes no input, and runs no pass.
     */
    public static final VesselProperties SEMA_TABLE = new VesselProperties(
            // Pixels: the basin is open 4..12 from its floor (y 10) up to the rim (y 12)
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 10.0F, 11.5F, VesselLimits.SEMA_OUTPUT.maxVolume()),
            Operation.NONE, 1, false, List.of(Technique.STANDARD), VesselLimits.SEMA_OUTPUT);

    /**
     * @return whether the vessel cycles through more than one technique, so the stylus can change it.
     */
    public boolean hasTechniques() {
        return this.techniques.size() > 1;
    }
}
