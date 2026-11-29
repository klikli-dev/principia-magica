// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.LiquidArea;

/**
 * Configuration of a vessel: the area of the liquid it shows. A vessel is its block and block entity type plus these properties.
 * <p>
 * Operations (union, light or dark) are attached to the vessels in later steps, the capacity and limits come from the vessel limits.
 *
 * @param liquid the area of the liquid in the vessel, which the renderer draws.
 */
public record VesselProperties(LiquidArea liquid) {

    public static final VesselProperties WABET_BASIN = new VesselProperties(
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 3.0F, 11.5F, VesselLimits.T1.maxVolume()));

    public static final VesselProperties STEEPING_JAR = new VesselProperties(
            new LiquidArea(5.0F, 11.0F, 5.0F, 11.0F, 2.0F, 13.5F, VesselLimits.T1.maxVolume()));
}
