// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import java.util.Optional;

/**
 * The limits of a libation vessel. A libation that exceeds them cannot be stored in the vessel, and an offering or operation that
 * would produce one is refused.
 *
 * @param maxLinks        the maximum number of links in a chain.
 * @param maxMultiplicity the maximum multiplicity of any link.
 * @param maxVolume       the maximum volume in mB.
 */
public record VesselLimits(int maxLinks, int maxMultiplicity, int maxVolume) {

    /**
     * The limits of all T1 vessels.
     */
    public static final VesselLimits T1 = new VesselLimits(4, 3, 2000);

    /**
     * The limits of T2 vessels (e.g. Libation Prisms and future Refinement vessels).
     */
    public static final VesselLimits T2 = new VesselLimits(6, 5, 8000);

    /**
     * The limits of T3 vessels (Great Work).
     */
    public static final VesselLimits T3 = new VesselLimits(8, 8, 32000);

    /**
     * The limits of the Lotus Vase and the Papyrus Vase, the pools that feed the Sema Table: the same chain limits, half the volume.
     */
    public static final VesselLimits VASE = new VesselLimits(4, 3, 1000);

    /**
     * The limits of the output of the Sema Table: no chain limits of its own, five measures of volume. The vessels it is fed from and
     * drained into enforce the limits of their tier.
     */
    public static final VesselLimits SEMA_OUTPUT = new VesselLimits(Integer.MAX_VALUE, Integer.MAX_VALUE, 500);

    /**
     * @return the reason the libation exceeds these limits, or empty if it is within them. Empty libations always fit.
     */
    public Optional<Outcome.Reason> check(Libation libation) {
        if (libation.isEmpty()) {
            return Optional.empty();
        }
        if (libation.chain().length() > this.maxLinks) {
            return Optional.of(Outcome.Reason.TOO_MANY_LINKS);
        }
        for (Link link : libation.chain().links()) {
            if (link.multiplicity() > this.maxMultiplicity) {
                return Optional.of(Outcome.Reason.TOO_HIGH_MULTIPLICITY);
            }
        }
        if (libation.volume() > this.maxVolume) {
            return Optional.of(Outcome.Reason.TOO_MUCH_VOLUME);
        }
        return Optional.empty();
    }

    /**
     * @return true if the libation is within these limits.
     */
    public boolean fits(Libation libation) {
        return this.check(libation).isEmpty();
    }
}
