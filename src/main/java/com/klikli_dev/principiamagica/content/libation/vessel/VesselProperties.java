// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.chain.Technique;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.LiquidArea;

import java.util.List;

/**
 * Configuration of a vessel: the area of the liquid it shows, the operation it runs once per pass and the techniques it can run.
 * A vessel is its block and block entity type plus these properties.
 *
 * @param liquid        the area of the liquid in the vessel, which the renderer draws.
 * @param operation     the operation of a pass, {@link Operation#NONE} for plain storage.
 * @param timeFactor    the multiplier of the pass time, see {@link VesselBlockEntity#passTime}.
 * @param lightDriven   whether the pass speed follows the light above the vessel, and needs {@link #MIN_LIGHT} to run at all.
 * @param techniques    the techniques the vessel cycles through, the first one is the default. {@link Technique#STANDARD} is always first.
 */
public record VesselProperties(LiquidArea liquid, Operation operation, int timeFactor, boolean lightDriven, List<Technique> techniques) {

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
            Operation.UNION_LIGHT, 1, true, UNION_TECHNIQUES);

    public static final VesselProperties STEEPING_JAR = new VesselProperties(
            new LiquidArea(5.0F, 11.0F, 5.0F, 11.0F, 2.0F, 13.5F, VesselLimits.T1.maxVolume()),
            Operation.UNION_DARK, 2, false, UNION_TECHNIQUES);

    public static final VesselProperties ALEMBIC = new VesselProperties(
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 3.0F, 8.5F, VesselLimits.T1.maxVolume()),
            Operation.DISTILLATION, 1, false, List.of(Technique.STANDARD, Technique.REVERSE));

    public static final VesselProperties NATRON_BED = new VesselProperties(
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 1.0F, 6.5F, VesselLimits.T1.maxVolume()),
            Operation.PURIFICATION, 1, false, List.of(Technique.STANDARD));

    public static final VesselProperties STORAGE_JAR = new VesselProperties(
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 3.0F, 13.5F, VesselLimits.T1.maxVolume()),
            Operation.NONE, 1, false, List.of(Technique.STANDARD));

    public static final VesselProperties DREGS_JAR = new VesselProperties(
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 2.0F, 10.5F, VesselLimits.T1.maxVolume()),
            Operation.NONE, 1, false, List.of(Technique.STANDARD));

    /**
     * The Nemset Jar builds chains from pours, see {@link NemsetJarBlockEntity}. It runs no pass.
     */
    public static final VesselProperties NEMSET_JAR = new VesselProperties(
            // Pixels: the surface stays 2 px below the top of the model (y 14), and 3 px above the old minimum
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 6.0F, 12.0F, VesselLimits.T1.maxVolume()),
            Operation.NONE, 1, false, List.of(Technique.STANDARD));

    /**
     * @return whether the vessel cycles through more than one technique, so the stylus can change it.
     */
    public boolean hasTechniques() {
        return this.techniques.size() > 1;
    }
}
