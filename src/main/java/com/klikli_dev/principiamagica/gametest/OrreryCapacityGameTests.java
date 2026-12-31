// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryCapacity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The pure capacity rules of the scribal orrery: the bounded scan, mirrored pairs, the water clock and research caps, range edges, mixed heights,
 * the strongest-orrery choice and the stable deterministic assignment of active orders to water clocks. No level is involved, so these are the
 * same numbers the client ghost preview uses.
 */
public final class OrreryCapacityGameTests {

    private static final BlockPos ORRERY = new BlockPos(0, 10, 0);

    private OrreryCapacityGameTests() {
    }

    private static BlockState clock() {
        return BlockRegistry.WATER_CLOCK.get().defaultBlockState();
    }

    private static BlockState ring() {
        return BlockRegistry.ASTROLABE_RING.get().defaultBlockState();
    }

    private static OrreryCapacity.Scan scan(Map<BlockPos, BlockState> blocks) {
        return OrreryCapacity.scan(ORRERY, blocks::get);
    }

    private static Map<BlockPos, BlockState> map() {
        return new HashMap<>();
    }

    /**
     * The capacity table: alone the orrery gives one order and depth three; each water clock adds one order up to the water clock cap; each
     * mirrored pair adds one extra of its kind; rings add depth; and research caps depth at three, five and eight.
     */
    public static void capacityTableIncludesSymmetryAndCaps(GameTestHelper helper) {
        OrreryCapacity.Result base = OrreryCapacity.evaluate(OrreryCapacity.Scan.EMPTY, 0);
        helper.assertTrue(base.orders() == 1 && base.depth() == 3 && !base.depthCapped(),
                "An empty orrery gives one order and depth three, got " + base);

        Map<BlockPos, BlockState> oneClock = map();
        oneClock.put(ORRERY.offset(1, 0, 0), clock());
        OrreryCapacity.Result one = OrreryCapacity.evaluate(scan(oneClock), 0);
        helper.assertTrue(one.orders() == 2 && one.depth() == 3, "One water clock adds one parallel order, got " + one);

        Map<BlockPos, BlockState> pair = map();
        pair.put(ORRERY.offset(2, 0, 1), clock());
        pair.put(ORRERY.offset(-2, 0, -1), clock());
        OrreryCapacity.Result paired = OrreryCapacity.evaluate(scan(pair), 0);
        helper.assertTrue(paired.clocks() == 2 && paired.clockPairs() == 1 && paired.orders() == 4,
                "A mirrored water clock pair gives two base orders and one extra, got " + paired);

        Map<BlockPos, BlockState> differentKind = map();
        differentKind.put(ORRERY.offset(2, 0, 1), clock());
        differentKind.put(ORRERY.offset(-2, 0, -1), ring());
        OrreryCapacity.Result mixed = OrreryCapacity.evaluate(scan(differentKind), 0);
        helper.assertTrue(mixed.clocks() == 1 && mixed.rings() == 1 && mixed.mirroredPairs() == 0,
                "Only the same kind forms a mirrored pair, got " + mixed);

        Map<BlockPos, BlockState> rings = map();
        rings.put(ORRERY.offset(1, 0, 0), ring());
        rings.put(ORRERY.offset(-1, 0, 0), ring());
        OrreryCapacity.Result ringPair = OrreryCapacity.evaluate(scan(rings), 0);
        helper.assertTrue(ringPair.rings() == 2 && ringPair.ringPairs() == 1 && ringPair.uncappedDepth() == 6,
                "Two rings plus their mirrored pair would give depth six, got " + ringPair);
        helper.assertTrue(ringPair.depth() == 3 && ringPair.depthCapped() && ringPair.researchCap() == 3,
                "Without research the depth is capped at three, got " + ringPair);

        OrreryCapacity.Result cappedFive = OrreryCapacity.evaluate(scan(rings), 1);
        helper.assertTrue(cappedFive.depth() == 5 && cappedFive.depthCapped() && cappedFive.researchCap() == 5,
                "The first research caps the depth at five, got " + cappedFive);

        OrreryCapacity.Result cappedEight = OrreryCapacity.evaluate(scan(rings), 2);
        helper.assertTrue(cappedEight.depth() == 6 && !cappedEight.depthCapped() && cappedEight.researchCap() == 8,
                "Six depth is not capped by the second research, got " + cappedEight);

        Map<BlockPos, BlockState> manyClocks = map();
        for (int index = 0; index < 4; index++) {
            manyClocks.put(ORRERY.offset(index + 1, 0, 0), clock());
            manyClocks.put(ORRERY.offset(0, 0, index + 1), clock());
        }
        manyClocks.put(ORRERY.offset(1, 0, 1), clock());
        OrreryCapacity.Result cappedClocks = OrreryCapacity.evaluate(scan(manyClocks), 0);
        helper.assertTrue(cappedClocks.clocks() == 9 && cappedClocks.countedClocks() == 8 && cappedClocks.orders() == 9,
                "At most eight water clocks are counted for orders, got " + cappedClocks);

        Map<BlockPos, BlockState> manyRings = map();
        for (int index = 0; index < 4; index++) {
            manyRings.put(ORRERY.offset(index + 1, 0, 0), ring());
        }
        manyRings.put(ORRERY.offset(0, 0, 1), ring());
        OrreryCapacity.Result cappedDepth = OrreryCapacity.evaluate(scan(manyRings), 2);
        helper.assertTrue(cappedDepth.uncappedDepth() == 8 && cappedDepth.depth() == 8 && !cappedDepth.depthCapped(),
                "Five rings reach eight depth at the second research, got " + cappedDepth);

        Map<BlockPos, BlockState> tooManyRings = map();
        for (int index = 0; index < 4; index++) {
            tooManyRings.put(ORRERY.offset(index + 1, 0, 0), ring());
        }
        tooManyRings.put(ORRERY.offset(0, 0, 1), ring());
        tooManyRings.put(ORRERY.offset(0, 0, 2), ring());
        OrreryCapacity.Result cappedAtEight = OrreryCapacity.evaluate(scan(tooManyRings), 2);
        helper.assertTrue(cappedAtEight.uncappedDepth() == 9 && cappedAtEight.depth() == 8 && cappedAtEight.depthCapped(),
                "Six rings would give nine depth, capped at eight, got " + cappedAtEight);
        helper.succeed();
    }

    /**
     * The scan range: four blocks horizontally, one below and four above are counted; one further out or below and one above are not. Only loaded
     * positions count, represented by a function returning null.
     */
    public static void scanIsBoundedByRangeAndLoads(GameTestHelper helper) {
        Map<BlockPos, BlockState> edge = map();
        edge.put(ORRERY.offset(4, 0, 0), clock());
        edge.put(ORRERY.offset(-4, 0, 0), clock());
        edge.put(ORRERY.offset(0, 0, 4), ring());
        edge.put(ORRERY.offset(0, 0, -4), ring());
        edge.put(ORRERY.offset(0, 4, 0), clock());
        edge.put(ORRERY.offset(0, -1, 0), ring());
        OrreryCapacity.Scan inRange = scan(edge);
        helper.assertTrue(inRange.clocks() == 3 && inRange.rings() == 3, "The edge positions are counted, got " + inRange);

        Map<BlockPos, BlockState> outside = map();
        outside.put(ORRERY.offset(5, 0, 0), clock());
        outside.put(ORRERY.offset(0, 0, -5), ring());
        outside.put(ORRERY.offset(0, 5, 0), clock());
        outside.put(ORRERY.offset(0, -2, 0), ring());
        outside.put(ORRERY, BlockRegistry.SCRIBAL_ORRERY.get().defaultBlockState());
        OrreryCapacity.Scan out = scan(outside);
        helper.assertTrue(out.clocks() == 0 && out.rings() == 0, "Out-of-range and own positions are not counted, got " + out);
        helper.succeed();
    }

    /**
     * Mirrored pairs need the same kind at the same height; mixed heights do not pair, and an axis water clock does not pair with itself.
     */
    public static void mirroredPairsNeedSameKindAndHeight(GameTestHelper helper) {
        Map<BlockPos, BlockState> mixedHeights = map();
        mixedHeights.put(ORRERY.offset(1, 0, 1), clock());
        mixedHeights.put(ORRERY.offset(-1, 0, -1), clock());
        mixedHeights.put(ORRERY.offset(-1, 1, -1), clock());
        OrreryCapacity.Result result = OrreryCapacity.evaluate(scan(mixedHeights), 0);
        helper.assertTrue(result.clocks() == 3 && result.clockPairs() == 1,
                "Only the same-height pair mirrors, got " + result);

        Map<BlockPos, BlockState> axis = map();
        axis.put(ORRERY.offset(0, 0, 2), clock());
        OrreryCapacity.Result axisResult = OrreryCapacity.evaluate(scan(axis), 0);
        helper.assertTrue(axisResult.clocks() == 1 && axisResult.clockPairs() == 0,
                "A water clock on the orrery's axis is no pair, got " + axisResult);
        helper.succeed();
    }

    /**
     * Several orreries do not add: the strongest one counts, comparing parallel orders first and plan depth second.
     */
    public static void strongestOrreryCountsNotTheSum(GameTestHelper helper) {
        Map<BlockPos, BlockState> first = map();
        first.put(ORRERY.offset(1, 0, 0), clock());
        first.put(ORRERY.offset(-1, 0, 0), clock());
        OrreryCapacity.Result orders = OrreryCapacity.evaluate(scan(first), 0);

        Map<BlockPos, BlockState> second = map();
        second.put(ORRERY.offset(2, 0, 0), ring());
        second.put(ORRERY.offset(-2, 0, 0), ring());
        second.put(ORRERY.offset(0, 0, 2), ring());
        second.put(ORRERY.offset(0, 0, -2), ring());
        OrreryCapacity.Result depth = OrreryCapacity.evaluate(scan(second), 2);

        OrreryCapacity.Result stronger = OrreryCapacity.stronger(orders, depth);
        helper.assertTrue(stronger == orders, "More orders is stronger, and the results do not sum, got " + stronger);
        helper.assertTrue(stronger.orders() == 4 && stronger.depth() == 3,
                "The strongest orrery keeps its own depth, not the other's rings, got " + stronger);
        helper.succeed();
    }

    /**
     * The assignment stays stable when an order ends, maps sorted orders to free clocks in scan order, leaves excess orders unshown, and is
     * unchanged when the same saved assignments are fed back as after a reload.
     */
    public static void assignmentsStayStableAndDeterministic(GameTestHelper helper) {
        BlockPos first = new BlockPos(1, 10, 0);
        BlockPos second = new BlockPos(-1, 10, 0);
        BlockPos third = new BlockPos(0, 10, 1);
        List<BlockPos> clocks = List.of(first, second, third);
        UUID orderA = new UUID(1, 0);
        UUID orderB = new UUID(2, 0);
        UUID orderC = new UUID(3, 0);

        Map<BlockPos, UUID> fresh = OrreryCapacity.assignOrders(clocks, List.of(orderB, orderA), Map.of());
        helper.assertTrue(fresh.size() == 2 && orderA.equals(fresh.get(first)) && orderB.equals(fresh.get(second)),
                "Two orders take the first two clocks in sorted id and scan order, got " + fresh);
        Map<BlockPos, UUID> repeated = OrreryCapacity.assignOrders(clocks, List.of(orderA, orderB), Map.of());
        helper.assertTrue(fresh.equals(repeated), "The same orders assign the same way, got " + repeated);

        Map<BlockPos, UUID> afterEnd = OrreryCapacity.assignOrders(clocks, List.of(orderB), fresh);
        helper.assertTrue(afterEnd.size() == 1 && orderB.equals(afterEnd.get(second)),
                "When the first order ends, the second stays on its clock, got " + afterEnd);

        Map<BlockPos, UUID> afterNew = OrreryCapacity.assignOrders(clocks, List.of(orderB, orderC), afterEnd);
        helper.assertTrue(orderB.equals(afterNew.get(second)) && orderC.equals(afterNew.get(first)),
                "A new order takes the free clock, the running one does not move, got " + afterNew);

        Map<BlockPos, UUID> reloaded = OrreryCapacity.assignOrders(clocks, List.of(orderB, orderC), afterNew);
        helper.assertTrue(reloaded.equals(afterNew), "Saved assignments survive a reload unchanged, got " + reloaded);

        Map<BlockPos, UUID> excess = OrreryCapacity.assignOrders(List.of(first, second), List.of(orderA, orderB, orderC), Map.of());
        helper.assertTrue(excess.size() == 2 && orderA.equals(excess.get(first)) && orderB.equals(excess.get(second)),
                "With more orders than clocks the rest stay unshown, got " + excess);

        Map<BlockPos, UUID> restored = new LinkedHashMap<>();
        restored.put(third, orderC);
        Map<BlockPos, UUID> kept = OrreryCapacity.assignOrders(clocks, List.of(orderA, orderB, orderC), restored);
        helper.assertTrue(orderC.equals(kept.get(third)) && kept.size() == 3,
                "A clock's saved order is kept while it is active, got " + kept);
        helper.succeed();
    }
}
