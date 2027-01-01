// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.Operations;
import com.klikli_dev.principiamagica.content.chain.Outcome;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.libation.LiquidArea;
import com.klikli_dev.principiamagica.content.principle.Principle;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

/**
 * Configuration of a vessel: the area of the liquid it shows, the operation it runs once per pass and the limits of the libation it
 * holds. A vessel is its block and block entity type plus these properties.
 *
 * @param liquid        the area of the liquid in the vessel, which the renderer draws.
 * @param operation     the operation of a pass, {@link Operation#NONE} for plain storage.
 * @param timeFactor    the pass time as a percentage of the base pass time, see {@link VesselBlockEntity#passTime}.
 * @param lightDriven   whether the pass speed follows the light above the vessel, and needs {@link #MIN_LIGHT} to run at all.
 * @param limits        the limits of the libation the vessel holds. Its maximum volume is the capacity of the vessel.
 */
public record VesselProperties(LiquidArea liquid, Operation operation, int timeFactor, boolean lightDriven, VesselLimits limits) {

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
        PURIFICATION,
        EXALTED_UNION_LIGHT,
        EXALTED_UNION_DARK,
        FERMENTATION
    }

    public static final VesselProperties WABET_BASIN = new VesselProperties(
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 3.0F, 11.5F, VesselLimits.T1.maxVolume()),
            Operation.UNION_LIGHT, 100, true, VesselLimits.T1);

    public static final VesselProperties STEEPING_JAR = new VesselProperties(
            new LiquidArea(5.0F, 11.0F, 5.0F, 11.0F, 2.0F, 13.5F, VesselLimits.T1.maxVolume()),
            Operation.UNION_DARK, 200, false, VesselLimits.T1);

    public static final VesselProperties ALEMBIC = new VesselProperties(
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 3.0F, 8.5F, VesselLimits.T1.maxVolume()),
            Operation.DISTILLATION, 50, false, VesselLimits.T1);

    public static final VesselProperties NATRON_BED = new VesselProperties(
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 1.0F, 6.5F, VesselLimits.T1.maxVolume()),
            Operation.PURIFICATION, 100, false, VesselLimits.T1);

    public static final VesselProperties STORAGE_JAR = new VesselProperties(
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 3.0F, 13.5F, VesselLimits.T1.maxVolume()),
            Operation.NONE, 100, false, VesselLimits.T1);

    public static final VesselProperties DREGS_JAR = new VesselProperties(
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 2.0F, 10.5F, VesselLimits.T1.maxVolume()),
            Operation.NONE, 100, false, VesselLimits.T1);

    /**
     * The Nemset Jar is a pool: it holds one identical chain, up to its capacity, and runs no pass. Libation drains out of it through an
     * open spout, a tap or a pipe like out of any vessel.
     */
    public static final VesselProperties NEMSET_JAR = new VesselProperties(
            // Pixels: the surface stays 2 px below the top of the model (y 14), and 3 px above the old minimum
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 6.0F, 12.0F, VesselLimits.T1.maxVolume()),
            Operation.NONE, 100, false, VesselLimits.T1);

    /**
     * The Lotus Vase is the base of the Sema Table's joins, a pool of one identical chain up to {@link VesselLimits#VASE}.
     */
    public static final VesselProperties LOTUS_VASE = new VesselProperties(
            // Pixels: the bowl is open 3..13 from its floor (y 5) up to the rim (y 12)
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 5.0F, 11.5F, VesselLimits.VASE.maxVolume()),
            Operation.NONE, 100, false, VesselLimits.VASE);

    /**
     * The Papyrus Vase is the addition of the Sema Table's joins, a pool of one identical chain up to {@link VesselLimits#VASE}.
     */
    public static final VesselProperties PAPYRUS_VASE = new VesselProperties(
            // Pixels: the column is open 4..12 from its floor (y 2) up through the umbel (y 16)
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 2.0F, 15.0F, VesselLimits.VASE.maxVolume()),
            Operation.NONE, 100, false, VesselLimits.VASE);

    /**
     * The Sema Table holds the output of its joins, see the Sema Table block entity. It takes no input, and runs no pass.
     */
    public static final VesselProperties SEMA_TABLE = new VesselProperties(
            // Pixels: the basin is open 4..12 from its floor (y 10) up to the rim (y 12)
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 10.0F, 11.5F, VesselLimits.SEMA_OUTPUT.maxVolume()),
            Operation.NONE, 100, false, VesselLimits.SEMA_OUTPUT);

    /**
     * The Lustral Basin reconciles and unites the light exalted principles, powered by a directed Solar beam. A T2 vessel.
     */
    public static final VesselProperties LUSTRAL_BASIN = new VesselProperties(
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 3.0F, 11.5F, VesselLimits.T2.maxVolume()),
            Operation.EXALTED_UNION_LIGHT, 150, false, VesselLimits.T2);

    /**
     * The Abzu Basin reconciles and unites the dark exalted principles, powered by a directed Lunar beam. A T2 vessel.
     */
    public static final VesselProperties ABZU_BASIN = new VesselProperties(
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 3.0F, 11.5F, VesselLimits.T2.maxVolume()),
            Operation.EXALTED_UNION_DARK, 150, false, VesselLimits.T2);

    /**
     * The Fermenting Vat turns the first link into its opposite and leaves Isfet behind.
     */
    public static final VesselProperties FERMENTING_VAT = new VesselProperties(
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 2.0F, 13.0F, VesselLimits.T2.maxVolume()),
            Operation.FERMENTATION, 200, false, VesselLimits.T2);

    /**
     * The Alabaster Amphora is the T2 storage vessel.
     */
    public static final VesselProperties ALABASTER_AMPHORA = new VesselProperties(
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 5.0F, 12.5F, VesselLimits.T2.maxVolume()),
            Operation.NONE, 100, false, VesselLimits.T2);

    /**
     * The Alabaster Lotus Vase is the T2 base pool of the Sema Table.
     */
    public static final VesselProperties ALABASTER_LOTUS_VASE = new VesselProperties(
            new LiquidArea(3.0F, 13.0F, 3.0F, 13.0F, 5.0F, 11.5F, VesselLimits.T2.maxVolume()),
            Operation.NONE, 100, false, VesselLimits.T2);

    /**
     * The Alabaster Papyrus Vase is the T2 addition pool of the Sema Table.
     */
    public static final VesselProperties ALABASTER_PAPYRUS_VASE = new VesselProperties(
            new LiquidArea(4.0F, 12.0F, 4.0F, 12.0F, 2.0F, 15.0F, VesselLimits.T2.maxVolume()),
            Operation.NONE, 100, false, VesselLimits.T2);

    /**
     * The reasons an operation gives that no volume can change: the chain itself can never be processed.
     */
    private static final EnumSet<Outcome.Reason> CHAIN_ONLY = EnumSet.of(Outcome.Reason.NO_UNITABLE_PAIR, Outcome.Reason.TOO_FEW_LINKS,
            Outcome.Reason.TOO_MANY_LINKS, Outcome.Reason.TOO_HIGH_MULTIPLICITY, Outcome.Reason.NO_OPPOSITE);

    /**
     * The reason the vessel can never process the libation, whatever its volume: the union has no unitable pair, the distillation has fewer
     * than two links, the purification has a single link of one, or the result would break the limits of its links. The vessel refuses such
     * libation at its door, so it never holds it. Empty if the libation can be processed, or if the vessel runs no pass.
     *
     * @param offered the libation offered to the vessel.
     * @return the reason it is refused, or empty.
     */
    public Optional<Outcome.Reason> refusal(Libation offered) {
        if (offered.isEmpty()) {
            return Optional.empty();
        }
        return switch (this.operation) {
            case NONE -> Optional.empty();
            case UNION_LIGHT -> chainOnly(Operations.union(offered, Principle.Polarity.LIGHT, this.limits));
            case UNION_DARK -> chainOnly(Operations.union(offered, Principle.Polarity.DARK, this.limits));
            case EXALTED_UNION_LIGHT -> chainOnly(Operations.exaltedUnion(offered, Principle.Polarity.LIGHT, this.limits));
            case EXALTED_UNION_DARK -> chainOnly(Operations.exaltedUnion(offered, Principle.Polarity.DARK, this.limits));
            case FERMENTATION -> chainOnly(Operations.ferment(offered, this.limits));
            case DISTILLATION -> chainOnly(Operations.distill(offered, this.limits));
            case PURIFICATION -> purificationRefusal(offered);
        };
    }

    /**
     * A single link of one cannot be purified: the main chain would be empty. Other purifications are chain-only refused only by the limits.
     */
    private Optional<Outcome.Reason> purificationRefusal(Libation offered) {
        List<Link> links = offered.chain().links();
        if (links.size() == 1 && links.getFirst().multiplicity() == 1) {
            return Optional.of(Outcome.Reason.MAIN_WOULD_EMPTY);
        }
        return chainOnly(Operations.purify(offered, this.limits));
    }

    /**
     * @return true if the reason of a blocked pass never clears by waiting: the chain can never be processed, or a purification would empty
     * the main chain. A vessel drains such contents, so they never leave it stuck, see {@link VesselBlockEntity#drainHold()}.
     */
    public static boolean isStuck(Outcome.Reason reason) {
        return CHAIN_ONLY.contains(reason) || reason == Outcome.Reason.MAIN_WOULD_EMPTY;
    }

    /**
     * @return the reason of a blocked outcome, if the reason is one that no volume changes.
     */
    private static Optional<Outcome.Reason> chainOnly(Outcome<?> outcome) {
        if (outcome instanceof Outcome.Blocked<?> blocked && CHAIN_ONLY.contains(blocked.reason())) {
            return Optional.of(blocked.reason());
        }
        return Optional.empty();
    }

}
