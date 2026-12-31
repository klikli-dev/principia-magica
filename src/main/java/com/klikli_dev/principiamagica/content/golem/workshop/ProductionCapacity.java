// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryCapacity;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlanner;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.ScribalOrreryBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.ScribalOrreryBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The planning capacity of a workshop: how deep a plan may go and how many productions may run at once. This is the one seam that decides where both
 * numbers come from. They follow the linkable scribal orreries of the workshop and the water clocks and astrolabe rings around the strongest one,
 * see {@link OrreryCapacity}; a workshop without a loaded orrery has one place and plan depth {@link #BASE_DEPTH}. Several linked orreries do not
 * add: the strongest one counts. Unloaded orreries and unloaded water clocks or rings do not count.
 * <p>
 * Planning capacity never depends on how many golems the workshop has: one golem can work through any number of places in turn, and a plan's depth
 * is a property of the workshop, not of its workforce. Losing an orrery, water clock or ring never cancels a running order; it only lowers what a new
 * start can use.
 */
public final class ProductionCapacity {

    /**
     * The plan depth of a workshop without a scribal orrery: the steps beyond it are not planned, see {@link ProductionPlanner}.
     */
    public static final int BASE_DEPTH = 2;

    /**
     * The planning capacity of one workshop.
     *
     * @param depth  the deepest plan the workshop may plan
     * @param places how many productions may hold a place in the workshop at once, at least one
     */
    public record Capacity(int depth, int places) {

        /**
         * @return how many parallel orders the workshop can run, the clearer name for {@link #places()}
         */
        public int orders() {
            return this.places;
        }
    }

    /**
     * The plan depth of each workshop that a test gave another one.
     */
    private static final Map<UUID, Integer> DEPTHS_FOR_TESTS = new HashMap<>();

    private ProductionCapacity() {
    }

    /**
     * Gives one workshop another plan depth, for the gametests.
     */
    public static void depthFor(UUID workshop, int depth) {
        DEPTHS_FOR_TESTS.put(workshop, depth);
    }

    /**
     * @return the planning capacity of the workshop from its loaded linked scribal orreries, the strongest one's surroundings and its owner's research
     */
    public static Capacity of(ServerLevel level, Workshop workshop) {
        OrreryCapacity.Result best = bestResult(level, workshop).orElse(null);
        if (best == null) {
            Integer test = DEPTHS_FOR_TESTS.get(workshop.id());
            return new Capacity(test != null ? test : BASE_DEPTH, 1);
        }
        Integer test = DEPTHS_FOR_TESTS.get(workshop.id());
        return new Capacity(test != null ? test : best.depth(), Math.max(1, best.orders()));
    }

    /**
     * @return the strongest loaded linked orrery result of the workshop, or empty when it has none loaded
     */
    public static Optional<OrreryCapacity.Result> bestResult(ServerLevel level, Workshop workshop) {
        ServerLevel own = Productions.ownLevelOf(level, workshop);
        OrreryCapacity.Result best = null;
        for (WorkshopPart part : workshop.parts()) {
            if (part.kind() != PartKind.ORRERY || !own.isLoaded(part.pos())) {
                continue;
            }
            if (!(own.getBlockState(part.pos()).getBlock() instanceof ScribalOrreryBlock)) {
                continue;
            }
            if (!(own.getBlockEntity(part.pos()) instanceof ScribalOrreryBlockEntity orrery)) {
                continue;
            }
            OrreryCapacity.Result result = OrreryCapacity.evaluate(orrery.scan(own), WorkshopResearch.levelOf(level, workshop));
            best = best == null ? result : OrreryCapacity.stronger(best, result);
        }
        return Optional.ofNullable(best);
    }

    /**
     * @return the capacity result of one linked orrery of the workshop, with its own water clocks, rings and mirrored pairs, for the HUD and the
     * right-click
     */
    public static OrreryCapacity.Result orreryAt(ServerLevel level, Workshop workshop, BlockPos orreryPos) {
        ServerLevel own = Productions.ownLevelOf(level, workshop);
        if (!own.isLoaded(orreryPos) || !(own.getBlockState(orreryPos).getBlock() instanceof ScribalOrreryBlock)
                || !(own.getBlockEntity(orreryPos) instanceof ScribalOrreryBlockEntity orrery)) {
            return OrreryCapacity.evaluate(OrreryCapacity.Scan.EMPTY, WorkshopResearch.levelOf(level, workshop));
        }
        return OrreryCapacity.evaluate(orrery.scan(own), WorkshopResearch.levelOf(level, workshop));
    }
}
