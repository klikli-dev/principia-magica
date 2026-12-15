// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.libation.seep.SeepJarBlockEntity;
import com.klikli_dev.principiamagica.content.libation.seep.SeepStreamPath;
import com.klikli_dev.principiamagica.content.libation.LiquidArea;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselProperties;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.phys.Vec3;

/**
 * The seep jar streams its water to the receivers within five blocks: the block below, a slab a few blocks to the
 * side, several receivers sharing, a receiver placed after the jar, and a receiver removed again. The water flies in
 * the stream before it arrives, a jar that ran dry resumes only at 100 mB, and water in flight to a removed receiver
 * comes back to the tank.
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

        helper.runAfterDelay(90, () -> {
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

        helper.runAfterDelay(220, () -> {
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

        helper.runAfterDelay(360, () -> {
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

        helper.runAfterDelay(180, () -> {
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
     * The stream route starts at the jar mouth, ends above the receiver, rises above the jar and bends over to above
     * the receiver for a receiver at a distance, launched straight up. The block below is a short near-vertical
     * stream with no waypoints, launched downwards.
     */
    public static void streamArcsFromJarToReceiver(GameTestHelper helper) {
        BlockPos jar = new BlockPos(3, 2, 3);
        BlockPos far = new BlockPos(7, 2, 3);
        BlockPos below = new BlockPos(3, 1, 3);

        SeepStreamPath.Route route = SeepStreamPath.route(jar, far);
        helper.assertTrue(route.start().distanceToSqr(SeepStreamPath.mouth(jar)) < 1.0E-9,
                "The stream should start at the jar mouth, starts at " + route.start());
        helper.assertTrue(route.end().distanceToSqr(SeepStreamPath.entry(far)) < 1.0E-9,
                "The stream should end above the receiver, ends at " + route.end());
        helper.assertTrue(route.waypoints().size() == 2,
                "A distant stream should bend above the jar and above the receiver, bends at " + route.waypoints());
        Vec3 lift = route.waypoints().get(0);
        Vec3 approach = route.waypoints().get(1);
        helper.assertTrue(Math.abs(lift.x - route.start().x) < 1.0E-9 && Math.abs(lift.z - route.start().z) < 1.0E-9 && lift.y > route.start().y,
                "The stream should rise straight up from the jar mouth, rises at " + lift);
        helper.assertTrue(Math.abs(approach.x - route.end().x) < 1.0E-9 && Math.abs(approach.z - route.end().z) < 1.0E-9 && approach.y > route.end().y,
                "The stream should drop straight down into the receiver, approaches at " + approach);
        helper.assertTrue(Math.abs(lift.y - approach.y) < 1.0E-9,
                "The bend over the top should run level, lift " + lift + ", approach " + approach);
        helper.assertTrue(route.launchDirection().y == 1.0 && route.launchDirection().x == 0.0 && route.launchDirection().z == 0.0,
                "A distant stream should launch straight up, launches " + route.launchDirection());
        helper.assertTrue(SeepStreamPath.arcsAboveChord(jar, far), "A distant stream should arc above its chord");

        SeepStreamPath.Route belowRoute = SeepStreamPath.route(jar, below);
        helper.assertTrue(!SeepStreamPath.arcsAboveChord(jar, below), "The stream to the block below should not arc up and over");
        helper.assertTrue(belowRoute.waypoints().isEmpty(),
                "The stream to the block below should be near-vertical without waypoints, bends at " + belowRoute.waypoints());
        helper.assertTrue(belowRoute.end().distanceToSqr(SeepStreamPath.entry(below)) < 1.0E-9,
                "The stream to the block below should end above it, ends at " + belowRoute.end());
        helper.assertTrue(belowRoute.launchDirection().y == -1.0 && belowRoute.launchDirection().x == 0.0 && belowRoute.launchDirection().z == 0.0,
                "The stream to the block below should launch downwards, launches " + belowRoute.launchDirection());

        int belowTicks = SeepStreamPath.travelTicks(jar, below);
        int farTicks = SeepStreamPath.travelTicks(jar, far);
        helper.assertTrue(belowTicks >= 1 && belowTicks < 25,
                "The short stream below should arrive quickly, takes " + belowTicks + " ticks");
        helper.assertTrue(farTicks > 100 && farTicks > belowTicks,
                "The long stream should take far longer than the one below, takes " + farTicks + " ticks");
        helper.assertTrue(farTicks == (int) Math.ceil(
                        SeepStreamPath.pathLength(route) / SeepStreamPath.HEAD_SPEED_BLOCKS_PER_TICK - 1.0E-9D),
                "The travel time should be the path length at the head speed, path " + SeepStreamPath.pathLength(route));
        helper.succeed();
    }

    /**
     * The drawn water level follows the tank fill against the tank capacity: the storage jar's area reshaped to the
     * jar's capacity, empty at the bottom of the jar and full at its top.
     */
    public static void waterLevelFollowsTankFill(GameTestHelper helper) {
        BlockPos jar = new BlockPos(3, 2, 3);
        helper.setBlock(jar, BlockRegistry.SEEP_JAR.get().defaultBlockState());
        SeepJarBlockEntity jarBe = jarAt(helper, jar);

        LiquidArea area = jarBe.liquidArea();
        LiquidArea storage = VesselProperties.STORAGE_JAR.liquid();
        helper.assertTrue(area.capacity() == jarBe.capacity(),
                "The drawn area should fill against the tank capacity, area " + area.capacity() + ", tank " + jarBe.capacity());
        helper.assertTrue(area.minX() == storage.minX() && area.maxX() == storage.maxX()
                        && area.bottom() == storage.bottom() && area.top() == storage.top(),
                "The drawn area should be the storage jar's area, area is " + area);
        helper.assertTrue(Math.abs(area.surfaceLevel(0.0F) - area.bottom()) < 1.0E-6F,
                "An empty tank should draw at the bottom, draws " + area.surfaceLevel(0.0F));
        helper.assertTrue(Math.abs(area.surfaceLevel(jarBe.capacity()) - area.top()) < 1.0E-6F,
                "A full tank should draw at the top, draws " + area.surfaceLevel(jarBe.capacity()));
        float half = area.surfaceLevel(jarBe.capacity() / 2.0F);
        helper.assertTrue(half > area.bottom() && half < area.top(),
                "A half-full tank should draw between bottom and top, draws " + half);
        helper.succeed();
    }

    /**
     * Water deducted from the jar flies in the stream first: four blocks away the receiver is still dry long after
     * the send, with the parcel in flight, and holds water only once the travel time has passed.
     */
    public static void deliveryWaitsForStreamTravel(GameTestHelper helper) {
        BlockPos jar = new BlockPos(3, 2, 3);
        BlockPos slab = new BlockPos(7, 2, 3);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        helper.setBlock(jar, BlockRegistry.SEEP_JAR.get().defaultBlockState());
        SeepJarBlockEntity jarBe = jarAt(helper, jar);
        LibationSlabBlockEntity slabBe = slabAt(helper, slab);
        int travel = SeepStreamPath.travelTicks(jar, slab);

        helper.runAfterDelay(100, () -> {
            helper.assertTrue(slabBe.getWater() == 0,
                    "The receiver should still be dry while its water is flying, holds " + slabBe.getWater());
            helper.assertTrue(jarBe.inFlightTo(helper.absolutePos(slab)) > 0,
                    "Water should be in flight to the receiver, in flight " + jarBe.inFlightTo(helper.absolutePos(slab)));
            helper.runAfterDelay(travel + 80, () -> {
                helper.assertTrue(slabBe.getWater() > 0,
                        "The receiver should hold water once the stream has arrived, holds " + slabBe.getWater());
                helper.succeed();
            });
        });
    }

    /**
     * After a send has emptied the tank the jar has run dry: it sends nothing while it gathers its first 50 mB again,
     * and streams only once it holds 100 mB, whose water then arrives at the receiver.
     */
    public static void hysteresisAfterRunningDry(GameTestHelper helper) {
        BlockPos jar = new BlockPos(3, 2, 3);
        BlockPos slab = new BlockPos(3, 1, 3);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        helper.setBlock(jar, BlockRegistry.SEEP_JAR.get().defaultBlockState());
        SeepJarBlockEntity jarBe = jarAt(helper, jar);
        LibationSlabBlockEntity slabBe = slabAt(helper, slab);
        BlockPos absSlab = helper.absolutePos(slab);

        int[] attempts = {0};
        Runnable[] poll = new Runnable[1];
        poll[0] = () -> {
            boolean dry = slabBe.getWater() > 0
                    && !jarBe.isStreaming()
                    && jarBe.streamTargets().isEmpty()
                    && jarBe.inFlightWater() == 0
                    && jarBe.getWater() > 0
                    && jarBe.getWater() < SeepJarBlockEntity.RESUME_THRESHOLD;
            if (dry) {
                int before = slabBe.getWater();
                int stored = jarBe.getWater();
                helper.runAfterDelay(10, () -> {
                    helper.assertTrue(jarBe.getWater() == stored && jarBe.inFlightWater() == 0 && slabBe.getWater() == before,
                            "Below " + SeepJarBlockEntity.RESUME_THRESHOLD + " mB after running dry nothing should be sent, stored "
                                    + jarBe.getWater() + ", in flight " + jarBe.inFlightWater() + ", receiver " + slabBe.getWater());
                    helper.runAfterDelay(25, () -> {
                        helper.assertTrue(jarBe.streamTargets().contains(absSlab) && jarBe.inFlightWater() > 0,
                                "At " + SeepJarBlockEntity.RESUME_THRESHOLD + " mB the jar should stream again, streams "
                                        + jarBe.streamTargets() + ", in flight " + jarBe.inFlightWater());
                        helper.runAfterDelay(60, () -> {
                            helper.assertTrue(slabBe.getWater() > before,
                                    "The resumed stream should refill the receiver, holds " + slabBe.getWater());
                            helper.succeed();
                        });
                    });
                });
                return;
            }
            if (++attempts[0] > 60) {
                helper.assertTrue(false, "The jar never ran dry after its first send, stored " + jarBe.getWater()
                        + ", streaming " + jarBe.isStreaming() + ", streams " + jarBe.streamTargets());
                return;
            }
            helper.runAfterDelay(5, poll[0]);
        };
        helper.runAfterDelay(5, poll[0]);
    }

    /**
     * A parcel in flight to a receiver that is removed on the way cannot be delivered: the tank gains the parcel back
     * when it would have arrived — more than the seep alone could add in the same window.
     */
    public static void inFlightReturnsWhenReceiverRemoved(GameTestHelper helper) {
        BlockPos jar = new BlockPos(3, 2, 3);
        BlockPos slab = new BlockPos(7, 2, 3);
        helper.setBlock(slab, BlockRegistry.LIBATION_SLAB.get().defaultBlockState());
        helper.setBlock(jar, BlockRegistry.SEEP_JAR.get().defaultBlockState());
        SeepJarBlockEntity jarBe = jarAt(helper, jar);
        BlockPos absSlab = helper.absolutePos(slab);
        int travel = SeepStreamPath.travelTicks(jar, slab);

        int[] attempts = {0};
        Runnable[] poll = new Runnable[1];
        poll[0] = () -> {
            int flying = jarBe.inFlightTo(absSlab);
            if (flying >= SeepJarBlockEntity.RESUME_THRESHOLD) {
                helper.destroyBlock(slab);
                helper.runAfterDelay(travel - 15, () -> {
                    int before = jarBe.getWater();
                    helper.assertTrue(jarBe.inFlightTo(absSlab) > 0,
                            "The parcel should still be flying just before it would have arrived, in flight "
                                    + jarBe.inFlightTo(absSlab));
                    helper.runAfterDelay(20, () -> {
                        helper.assertTrue(jarBe.inFlightTo(absSlab) == 0,
                                "The parcel should be settled once it would have arrived, in flight "
                                        + jarBe.inFlightTo(absSlab));
                        helper.assertTrue(jarBe.getWater() - before >= flying,
                                "The removed receiver's parcel should return to the tank, tank went from " + before
                                        + " to " + jarBe.getWater() + " around an arrival of " + flying);
                        helper.succeed();
                    });
                });
                return;
            }
            if (++attempts[0] > 40) {
                helper.assertTrue(false, "No parcel ever flew to the receiver, in flight " + jarBe.inFlightTo(absSlab));
                return;
            }
            helper.runAfterDelay(5, poll[0]);
        };
        helper.runAfterDelay(5, poll[0]);
    }

    /**
     * The drawn width of a stream follows the flow it carries to its receiver: monotonic, clearly thinner for small
     * flows, the Sema radius at the reference flow, and clamped for the largest.
     */
    public static void streamRadiusFollowsFlow(GameTestHelper helper) {
        int[] flows = {0, 1, 10, 25, 50, 75, 100, 150, 250, 400, 500, 750, 1000, Integer.MAX_VALUE};
        float previous = -1.0F;
        for (int flow : flows) {
            float radius = SeepStreamPath.streamRadius(flow);
            helper.assertTrue(radius >= SeepStreamPath.MIN_STREAM_RADIUS - 1.0E-6F
                            && radius <= SeepStreamPath.MAX_STREAM_RADIUS + 1.0E-6F,
                    "The radius of a flow of " + flow + " should stay clamped, is " + radius);
            helper.assertTrue(radius >= previous - 1.0E-6F,
                    "The radius should grow with the flow, flow " + flow + " draws " + radius + " after " + previous);
            previous = radius;
        }
        helper.assertTrue(Math.abs(SeepStreamPath.streamRadius(0) - SeepStreamPath.MIN_STREAM_RADIUS) < 1.0E-6F,
                "No flow should draw the thinnest stream");
        helper.assertTrue(SeepStreamPath.streamRadius(25) <= 0.06F
                        && SeepStreamPath.streamRadius(50) < SeepStreamPath.streamRadius(100),
                "A small flow should draw a clearly thinner stream than a full one, 25 mB draws "
                        + SeepStreamPath.streamRadius(25) + ", 100 mB draws " + SeepStreamPath.streamRadius(100));
        helper.assertTrue(Math.abs(SeepStreamPath.streamRadius(SeepStreamPath.STREAM_RADIUS_REFERENCE_FLOW)
                        - SeepStreamPath.SEMA_STREAM_RADIUS) < 1.0E-6F,
                "The reference flow should draw the Sema radius");
        helper.assertTrue(Math.abs(SeepStreamPath.streamRadius(Integer.MAX_VALUE) - SeepStreamPath.MAX_STREAM_RADIUS) < 1.0E-6F,
                "The largest flows should draw the widest stream");
        helper.succeed();
    }

    private static SeepJarBlockEntity jarAt(GameTestHelper helper, BlockPos relative) {
        return (SeepJarBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(relative));
    }

    private static LibationSlabBlockEntity slabAt(GameTestHelper helper, BlockPos relative) {
        return (LibationSlabBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(relative));
    }
}
