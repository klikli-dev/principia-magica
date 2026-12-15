// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.libation.seep.SeepJarBlockEntity;
import com.klikli_dev.principiamagica.content.libation.seep.SeepStreamPath;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;

/**
 * The seep jar streams its water to the receivers within five blocks: the block below, a slab a few blocks to the
 * side, several receivers sharing, a receiver placed after the jar, and a receiver removed again.
 */
public class SeepJarGameTests {

    /**
     * The slab directly below the jar is a receiver like any other in range, and took the seeped water.
     */
    public static void suppliesBlockBelow(GameTestHelper helper) {
        BlockPos jar = new BlockPos(3, 2, 3);
        BlockPos slab = new BlockPos(3, 1, 3);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        helper.setBlock(jar, BlockRegistry.SEEP_JAR.get().defaultBlockState());
        SeepJarBlockEntity jarBe = jarAt(helper, jar);
        LibationSlabBlockEntity slabBe = slabAt(helper, slab);

        helper.runAfterDelay(80, () -> {
            helper.assertTrue(slabBe.getWater() > 0, "The slab below the jar should hold seeped water, holds " + slabBe.getWater());
            helper.assertTrue(jarBe.waterTargets().contains(helper.absolutePos(slab)),
                    "The slab below should be a cached receiver, receivers are " + jarBe.waterTargets());
            helper.assertTrue(jarBe.streamTargets().contains(helper.absolutePos(slab)),
                    "The slab below should be streamed to, streams are " + jarBe.streamTargets());
            helper.succeed();
        });
    }

    /**
     * A slab three blocks to the side, not below the jar, is within the sphere of radius five and gets water.
     */
    public static void suppliesNearbySlabWithinRange(GameTestHelper helper) {
        BlockPos jar = new BlockPos(3, 2, 3);
        BlockPos slab = new BlockPos(6, 2, 3);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        helper.setBlock(jar, BlockRegistry.SEEP_JAR.get().defaultBlockState());
        LibationSlabBlockEntity slabBe = slabAt(helper, slab);

        helper.runAfterDelay(80, () -> {
            helper.assertTrue(slabBe.getWater() > 0, "The slab within range should hold seeped water, holds " + slabBe.getWater());
            helper.succeed();
        });
    }

    /**
     * A slab six blocks away is outside the sphere: the jar keeps seeping into its own tank and the slab stays dry.
     */
    public static void outOfRangeGetsNothing(GameTestHelper helper) {
        BlockPos jar = new BlockPos(2, 2, 3);
        BlockPos slab = new BlockPos(8, 2, 3);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        helper.setBlock(jar, BlockRegistry.SEEP_JAR.get().defaultBlockState());
        SeepJarBlockEntity jarBe = jarAt(helper, jar);
        LibationSlabBlockEntity slabBe = slabAt(helper, slab);

        helper.runAfterDelay(160, () -> {
            helper.assertTrue(slabBe.getWater() == 0, "The slab out of range should hold no water, holds " + slabBe.getWater());
            helper.assertTrue(jarBe.getWater() > 0, "The jar should keep its seeped water in its tank, holds " + jarBe.getWater());
            helper.assertTrue(!jarBe.waterTargets().contains(helper.absolutePos(slab)),
                    "The slab out of range should not be a cached receiver, receivers are " + jarBe.waterTargets());
            helper.succeed();
        });
    }

    /**
     * Two receivers share the seeped water about evenly over the cycles.
     */
    public static void multipleTargetsShare(GameTestHelper helper) {
        BlockPos jar = new BlockPos(5, 2, 5);
        BlockPos west = new BlockPos(2, 2, 5);
        BlockPos east = new BlockPos(8, 2, 5);
        helper.setBlock(west, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        helper.setBlock(east, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        helper.setBlock(jar, BlockRegistry.SEEP_JAR.get().defaultBlockState());
        LibationSlabBlockEntity westBe = slabAt(helper, west);
        LibationSlabBlockEntity eastBe = slabAt(helper, east);

        helper.runAfterDelay(320, () -> {
            int westWater = westBe.getWater();
            int eastWater = eastBe.getWater();
            helper.assertTrue(westWater > 0 && eastWater > 0,
                    "Both receivers should hold seeped water, west " + westWater + ", east " + eastWater);
            helper.assertTrue(Math.abs(westWater - eastWater) <= SeepJarBlockEntity.BASE_RATE,
                    "The receivers should share about evenly, west " + westWater + ", east " + eastWater);
            helper.succeed();
        });
    }

    /**
     * A receiver placed after the jar is picked up by the next rescan and supplied from then on.
     */
    public static void targetPlacedAfterJarIsPickedUp(GameTestHelper helper) {
        BlockPos jar = new BlockPos(3, 2, 3);
        BlockPos slab = new BlockPos(5, 2, 3);
        helper.setBlock(jar, BlockRegistry.SEEP_JAR.get().defaultBlockState());
        SeepJarBlockEntity jarBe = jarAt(helper, jar);

        helper.runAfterDelay(40, () -> {
            helper.assertTrue(jarBe.waterTargets().isEmpty(), "The jar starts without receivers, has " + jarBe.waterTargets());
            helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
            LibationSlabBlockEntity slabBe = slabAt(helper, slab);

            helper.runAfterDelay(300, () -> {
                helper.assertTrue(slabBe.getWater() > 0,
                        "The slab placed after the jar should be picked up and hold water, holds " + slabBe.getWater());
                helper.assertTrue(jarBe.waterTargets().contains(helper.absolutePos(slab)),
                        "The slab placed after the jar should be a cached receiver, receivers are " + jarBe.waterTargets());
                helper.succeed();
            });
        });
    }

    /**
     * A removed receiver is dropped: the jar stops streaming to it and its water stays in the tank instead.
     */
    public static void removedTargetIsDropped(GameTestHelper helper) {
        BlockPos jar = new BlockPos(3, 2, 3);
        BlockPos slab = new BlockPos(5, 2, 3);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        helper.setBlock(jar, BlockRegistry.SEEP_JAR.get().defaultBlockState());
        SeepJarBlockEntity jarBe = jarAt(helper, jar);
        LibationSlabBlockEntity slabBe = slabAt(helper, slab);

        helper.runAfterDelay(120, () -> {
            helper.assertTrue(slabBe.getWater() > 0, "The slab should hold seeped water before it is removed, holds " + slabBe.getWater());
            helper.assertTrue(jarBe.waterTargets().contains(helper.absolutePos(slab)),
                    "The slab should be a cached receiver before it is removed, receivers are " + jarBe.waterTargets());

            helper.destroyBlock(slab);
            helper.runAfterDelay(200, () -> {
                helper.assertTrue(!jarBe.waterTargets().contains(helper.absolutePos(slab)),
                        "The removed slab should be dropped, receivers are " + jarBe.waterTargets());
                helper.assertTrue(!jarBe.streamTargets().contains(helper.absolutePos(slab)),
                        "The removed slab should no longer be streamed to, streams are " + jarBe.streamTargets());
                helper.assertTrue(jarBe.getWater() > 0,
                        "With no receiver the seeped water should stay in the tank, holds " + jarBe.getWater());
                helper.succeed();
            });
        });
    }

    /**
     * Another seep jar in range is never a receiver, in either direction.
     */
    public static void otherSeepJarIsNotATarget(GameTestHelper helper) {
        BlockPos first = new BlockPos(3, 2, 3);
        BlockPos second = new BlockPos(5, 2, 3);
        helper.setBlock(first, BlockRegistry.SEEP_JAR.get().defaultBlockState());
        helper.setBlock(second, BlockRegistry.SEEP_JAR.get().defaultBlockState());
        SeepJarBlockEntity firstBe = jarAt(helper, first);
        SeepJarBlockEntity secondBe = jarAt(helper, second);

        helper.runAfterDelay(100, () -> {
            helper.assertTrue(!firstBe.waterTargets().contains(helper.absolutePos(second)),
                    "A seep jar should not receive from its neighbour, receivers are " + firstBe.waterTargets());
            helper.assertTrue(!secondBe.waterTargets().contains(helper.absolutePos(first)),
                    "A seep jar should not receive from its neighbour, receivers are " + secondBe.waterTargets());
            helper.succeed();
        });
    }

    /**
     * The stream path starts at the jar mouth, ends above the receiver, and arcs above the straight chord between
     * them for a receiver at a distance. The block below is a short near-vertical stream.
     */
    public static void streamArcsFromJarToReceiver(GameTestHelper helper) {
        BlockPos jar = new BlockPos(3, 2, 3);
        BlockPos far = new BlockPos(7, 2, 3);
        BlockPos below = new BlockPos(3, 1, 3);

        Vec3 start = SeepStreamPath.point(jar, far, 0.0, 0.0);
        Vec3 end = SeepStreamPath.point(jar, far, 1.0, 0.0);
        helper.assertTrue(start.distanceToSqr(SeepStreamPath.mouth(jar)) < 1.0E-9, "The stream should start at the jar mouth, starts at " + start);
        helper.assertTrue(end.distanceToSqr(SeepStreamPath.entry(far)) < 1.0E-9, "The stream should end above the receiver, ends at " + end);
        helper.assertTrue(SeepStreamPath.arcsAboveChord(jar, far), "A distant stream should arc above its chord");
        helper.assertTrue(!SeepStreamPath.arcsAboveChord(jar, below), "The stream to the block below should not arc up and over");
        Vec3 belowEnd = SeepStreamPath.point(jar, below, 1.0, 0.0);
        helper.assertTrue(belowEnd.distanceToSqr(SeepStreamPath.entry(below)) < 1.0E-9,
                "The stream to the block below should end above it, ends at " + belowEnd);
        helper.succeed();
    }

    private static SeepJarBlockEntity jarAt(GameTestHelper helper, BlockPos relative) {
        return (SeepJarBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(relative));
    }

    private static LibationSlabBlockEntity slabAt(GameTestHelper helper, BlockPos relative) {
        return (LibationSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(relative));
    }
}
