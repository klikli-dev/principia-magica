// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lift;

import com.klikli_dev.principiamagica.content.chain.VesselLimits;

/**
 * The tier of a {@link FireLiftBlockEntity}: how many risers stacked on it are served, and the limits of its tank.
 *
 * @param maxRisers the most risers stacked on the lift that are served. Risers above the limit get no libation.
 * @param limits    the limits of the tank of the lift.
 */
public record LiftTier(int maxRisers, VesselLimits limits) {

    /**
     * The first tier: eight risers, a tank of 500 mB.
     */
    public static final LiftTier T1 = new LiftTier(8, new VesselLimits(VesselLimits.T3.maxLinks(), VesselLimits.T3.maxMultiplicity(), 500));
}
