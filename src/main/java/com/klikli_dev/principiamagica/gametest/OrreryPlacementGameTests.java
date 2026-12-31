// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryAnimation;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryCapacity;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryPlacement;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryPlacementServer;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The pure placement math of the floor-standing water clock and astrolabe ring (suggestions, floor support, mirror priority, selection, free
 * placement, preview and animation) and the server validation of the ghost placement payload.
 */
public final class OrreryPlacementGameTests {

    private static final BlockPos ORRERY = new BlockPos(0, 10, 0);

    private OrreryPlacementGameTests() {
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

    private static void assertNear(GameTestHelper helper, float actual, float expected, String message) {
        helper.assertTrue(Math.abs(actual - expected) < 1.0E-4F, message + " expected " + expected + ", got " + actual);
    }

    /**
     * The suggested spots are the four cardinal and four diagonal water clocks at the orrery's own height and the four cardinal rings at height
     * +1.
     */
    public static void suggestionsFollowThePattern(GameTestHelper helper) {
        List<BlockPos> clocks = OrreryPlacement.suggestedPositions(ORRERY, OrreryCapacity.Part.CLOCK);
        Set<BlockPos> clockOffsets = new HashSet<>();
        for (BlockPos pos : clocks) {
            clockOffsets.add(pos.subtract(ORRERY));
            helper.assertTrue(pos.getY() == ORRERY.getY(), "A water clock suggestion is at the orrery's height, got " + pos);
            helper.assertTrue(OrreryCapacity.isInRange(ORRERY, pos), "A water clock suggestion is in range, got " + pos);
        }
        helper.assertTrue(clocks.size() == 8, "There are eight water clock suggestions, got " + clocks.size());
        for (int[] offset : new int[][]{{3, 0}, {-3, 0}, {0, 3}, {0, -3}, {2, 2}, {-2, 2}, {2, -2}, {-2, -2}}) {
            helper.assertTrue(clockOffsets.contains(new BlockPos(offset[0], 0, offset[1])),
                    "Missing water clock suggestion " + offset[0] + "," + offset[1]);
        }

        List<BlockPos> rings = OrreryPlacement.suggestedPositions(ORRERY, OrreryCapacity.Part.RING);
        Set<BlockPos> ringOffsets = new HashSet<>();
        for (BlockPos pos : rings) {
            ringOffsets.add(pos.subtract(ORRERY));
            helper.assertTrue(pos.getY() == ORRERY.getY() + 1, "A ring suggestion is at height +1, got " + pos);
            helper.assertTrue(OrreryCapacity.isInRange(ORRERY, pos), "A ring suggestion is in range, got " + pos);
        }
        helper.assertTrue(rings.size() == 4, "There are four ring suggestions, got " + rings.size());
        for (int[] offset : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
            helper.assertTrue(ringOffsets.contains(new BlockPos(offset[0], 1, offset[1])),
                    "Missing ring suggestion " + offset[0] + "," + offset[1]);
        }
        helper.assertTrue(!OrreryCapacity.isInRange(ORRERY, ORRERY.offset(5, 0, 0)), "Five blocks out is outside the range");
        helper.assertTrue(!OrreryCapacity.isInRange(ORRERY, ORRERY.offset(0, 5, 0)), "Five blocks above is outside the range");
        helper.succeed();
    }

    /**
     * Ghosts skip obstructed spots, gold mirror ghosts take priority over suggested spots, mirror positions outside the suggestions are added,
     * paired blocks produce no mirror ghost, and water clocks only show ghosts where the support predicate has a sturdy floor. Water clocks get no
     * free mid-air ghost while rings keep theirs.
     */
    public static void ghostListMirrorsAndSkipsObstructions(GameTestHelper helper) {
        Map<BlockPos, BlockState> blocks = map();
        blocks.put(ORRERY.offset(3, 0, 0), clock());
        OrreryCapacity.Scan scan = scan(blocks);
        Set<BlockPos> occupied = new HashSet<>();
        occupied.add(ORRERY.offset(0, 0, 3));
        List<OrreryPlacement.Ghost> ghosts = OrreryPlacement.ghosts(ORRERY, scan, OrreryCapacity.Part.CLOCK,
                pos -> !occupied.contains(pos), pos -> true, Direction.NORTH, null);
        helper.assertTrue(!ghosts.isEmpty() && ghosts.getFirst().kind() == OrreryPlacement.GhostKind.MIRROR
                        && ghosts.getFirst().pos().equals(ORRERY.offset(-3, 0, 0)),
                "The mirror of the unpaired water clock is the first, gold ghost, got " + ghosts);
        long atMirror = ghosts.stream().filter(ghost -> ghost.pos().equals(ORRERY.offset(-3, 0, 0))).count();
        helper.assertTrue(atMirror == 1, "The mirror position is listed once, got " + atMirror);
        helper.assertTrue(ghosts.stream().noneMatch(ghost -> ghost.pos().equals(ORRERY.offset(0, 0, 3))),
                "An obstructed suggestion is skipped");
        helper.assertTrue(ghosts.size() <= OrreryPlacement.MAX_GHOSTS, "The ghost count is bounded, got " + ghosts.size());

        Set<BlockPos> floor = Set.of(ORRERY.offset(3, 0, 0), ORRERY.offset(-3, 0, 0), ORRERY.offset(0, 0, 3));
        List<OrreryPlacement.Ghost> onFloor = OrreryPlacement.ghosts(ORRERY, scan, OrreryCapacity.Part.CLOCK,
                pos -> true, floor::contains, Direction.NORTH, null);
        helper.assertTrue(!onFloor.isEmpty() && onFloor.stream().allMatch(ghost -> floor.contains(ghost.pos())),
                "Water clock ghosts only appear above a sturdy floor, got " + onFloor);
        helper.assertTrue(onFloor.stream().noneMatch(ghost -> ghost.pos().equals(ORRERY.offset(2, 0, 2))),
                "A spot without a floor gets no suggestion");

        Map<BlockPos, BlockState> paired = map();
        paired.put(ORRERY.offset(3, 0, 0), clock());
        paired.put(ORRERY.offset(-3, 0, 0), clock());
        List<OrreryPlacement.Ghost> pairedGhosts = OrreryPlacement.ghosts(ORRERY, scan(paired), OrreryCapacity.Part.CLOCK,
                pos -> true, pos -> true, Direction.NORTH, null);
        helper.assertTrue(pairedGhosts.stream().noneMatch(ghost -> ghost.kind() == OrreryPlacement.GhostKind.MIRROR),
                "A mirrored pair needs no mirror ghost, got " + pairedGhosts);

        Map<BlockPos, BlockState> outside = map();
        outside.put(ORRERY.offset(1, 0, 2), clock());
        List<OrreryPlacement.Ghost> outsideGhosts = OrreryPlacement.ghosts(ORRERY, scan(outside), OrreryCapacity.Part.CLOCK,
                pos -> true, pos -> true, Direction.NORTH, null);
        helper.assertTrue(outsideGhosts.stream().anyMatch(ghost -> ghost.kind() == OrreryPlacement.GhostKind.MIRROR
                        && ghost.pos().equals(ORRERY.offset(-1, 0, -2))),
                "A mirror outside the suggestions still gets a gold ghost, got " + outsideGhosts);

        OrreryPlacement.Ghost free = new OrreryPlacement.Ghost(ORRERY.offset(0, 4, 1), OrreryPlacement.GhostKind.FREE, Direction.SOUTH);
        List<OrreryPlacement.Ghost> clockWithFree = OrreryPlacement.ghosts(ORRERY, scan(blocks), OrreryCapacity.Part.CLOCK,
                pos -> !occupied.contains(pos), pos -> true, Direction.NORTH, free);
        helper.assertTrue(clockWithFree.stream().noneMatch(ghost -> ghost.kind() == OrreryPlacement.GhostKind.FREE),
                "A water clock gets no free mid-air ghost, got " + clockWithFree);
        List<OrreryPlacement.Ghost> ringWithFree = OrreryPlacement.ghosts(ORRERY, scan(blocks), OrreryCapacity.Part.RING,
                pos -> true, pos -> true, Direction.NORTH, free);
        helper.assertTrue(ringWithFree.contains(free), "A ring keeps the free ghost when its position is unique");
        helper.succeed();
    }

    /**
     * Ray selection picks the nearest ghost within reach, lets a nearer block face win, and the free placement math clamps the distance.
     */
    public static void selectionAndFreePlacementMath(GameTestHelper helper) {
        BlockPos target = new BlockPos(2, 10, 0);
        List<OrreryPlacement.Ghost> ghosts = List.of(new OrreryPlacement.Ghost(target, OrreryPlacement.GhostKind.SUGGESTED, Direction.WEST));
        Vec3 eye = new Vec3(0.5, 10.5, 0.5);
        Vec3 look = new Vec3(1.0, 0.0, 0.0);
        var selected = OrreryPlacement.select(eye, look, 5.0, ghosts, Double.POSITIVE_INFINITY);
        helper.assertTrue(selected.isPresent() && selected.get().pos().equals(target), "The aimed ghost is selected, got " + selected);
        helper.assertTrue(OrreryPlacement.select(eye, look, 5.0, ghosts, 1.0).isEmpty(),
                "A nearer block face wins over the ghost");
        helper.assertTrue(OrreryPlacement.select(eye, look, 1.0, ghosts, Double.POSITIVE_INFINITY).isEmpty(),
                "A ghost beyond reach is not selected");

        BlockPos freeTarget = OrreryPlacement.freeTarget(new Vec3(0.0, 1.62, 0.0), new Vec3(0.0, 0.0, 1.0), 3.0);
        helper.assertTrue(freeTarget.equals(new BlockPos(0, 1, 3)), "The free target is about three blocks ahead, got " + freeTarget);
        assertNear(helper, (float) OrreryPlacement.adjustFreeDistance(3.0, 1, 4.5), 3.5F, "Scroll up moves the free ghost out");
        assertNear(helper, (float) OrreryPlacement.adjustFreeDistance(3.0, 100, 4.5), 4.5F, "The free distance is clamped by reach");
        assertNear(helper, (float) OrreryPlacement.adjustFreeDistance(3.0, -100, 4.5), 1.0F, "The free distance has a minimum");
        assertNear(helper, (float) OrreryPlacement.adjustFreeDistance(3.0, 100, 2.0), 2.0F, "A shorter reach clamps the free distance");

        Direction facing = OrreryPlacement.facing(ORRERY, OrreryCapacity.Scan.EMPTY, ORRERY.offset(3, 0, 0),
                OrreryCapacity.Part.CLOCK, Direction.NORTH);
        helper.assertTrue(facing == Direction.WEST, "A suggested water clock faces the orrery, got " + facing);
        Direction freeFacing = OrreryPlacement.facing(ORRERY, OrreryCapacity.Scan.EMPTY, ORRERY.offset(1, 0, 1),
                OrreryCapacity.Part.CLOCK, Direction.NORTH);
        helper.assertTrue(freeFacing == Direction.SOUTH, "A free placement faces the player, got " + freeFacing);
        helper.assertTrue(OrreryPlacement.facing(null, OrreryCapacity.Scan.EMPTY, ORRERY.offset(1, 0, 1),
                OrreryCapacity.Part.RING, Direction.EAST) == Direction.WEST, "Without an orrery the placement faces the player");
        helper.succeed();
    }

    /**
     * The preview adds the hypothetical block through OrreryCapacity: orders and mirrored pairs for water clocks, depth and the research cap
     * for rings, and the water clock cap.
     */
    public static void previewUsesCapacityWithHypotheticalPlacement(GameTestHelper helper) {
        OrreryPlacement.Preview single = OrreryPlacement.preview(ORRERY, OrreryCapacity.Scan.EMPTY, ORRERY.offset(3, 0, 0),
                OrreryCapacity.Part.CLOCK, 0);
        helper.assertTrue(single.inRange() && single.orderGain() == 1 && !single.mirroredPair() && !single.clockCapReached(),
                "A single water clock adds one order, got " + single);

        Map<BlockPos, BlockState> paired = map();
        paired.put(ORRERY.offset(-3, 0, 0), clock());
        OrreryPlacement.Preview mirror = OrreryPlacement.preview(ORRERY, scan(paired), ORRERY.offset(3, 0, 0),
                OrreryCapacity.Part.CLOCK, 0);
        helper.assertTrue(mirror.inRange() && mirror.mirroredPair() && mirror.orderGain() == 2
                        && mirror.before().orders() == 2 && mirror.after().orders() == 4,
                "A mirrored water clock adds two orders, got " + mirror);

        Map<BlockPos, BlockState> eight = map();
        for (int index = 1; index <= 4; index++) {
            eight.put(ORRERY.offset(index, 0, 0), clock());
            eight.put(ORRERY.offset(index, 0, 1), clock());
        }
        OrreryPlacement.Preview capped = OrreryPlacement.preview(ORRERY, scan(eight), ORRERY.offset(4, 0, 2),
                OrreryCapacity.Part.CLOCK, 0);
        helper.assertTrue(capped.inRange() && capped.clockCapReached() && capped.orderGain() == 0
                        && !capped.mirroredPair(),
                "A ninth unpaired water clock adds no order and reaches the water clock cap, got " + capped);

        OrreryPlacement.Preview cappedDepth = OrreryPlacement.preview(ORRERY, ORRERY_SCAN_EMPTY, ORRERY.offset(2, 3, 0),
                OrreryCapacity.Part.RING, 0);
        helper.assertTrue(cappedDepth.inRange() && cappedDepth.depthGain() == 0 && cappedDepth.depthCapped(),
                "A ring over the research cap does not add depth, got " + cappedDepth);

        OrreryPlacement.Preview deeper = OrreryPlacement.preview(ORRERY, ORRERY_SCAN_EMPTY, ORRERY.offset(2, 3, 0),
                OrreryCapacity.Part.RING, 1);
        helper.assertTrue(deeper.inRange() && deeper.depthGain() == 1 && !deeper.depthCapped(),
                "A ring under the research cap adds one depth, got " + deeper);

        OrreryPlacement.Preview outside = OrreryPlacement.preview(ORRERY, ORRERY_SCAN_EMPTY, ORRERY.offset(5, 0, 0),
                OrreryCapacity.Part.CLOCK, 0);
        helper.assertTrue(!outside.inRange() && outside.before() == null && outside.after() == null,
                "A target outside the range reports no capacity, got " + outside);
        helper.succeed();
    }

    private static final OrreryCapacity.Scan ORRERY_SCAN_EMPTY = OrreryCapacity.Scan.EMPTY;

    /**
     * The nearest orrery is chosen by centre distance and a ring counts when an orrery is in its range.
     */
    public static void nearestOrreryAndRingCounts(GameTestHelper helper) {
        BlockPos near = new BlockPos(3, 10, 0);
        BlockPos nearer = new BlockPos(-2, 10, 0);
        var found = OrreryPlacement.nearestOrrery(new BlockPos(0, 10, 0),
                pos -> pos.equals(near) || pos.equals(nearer), 4, -4, 4, 10.0);
        helper.assertTrue(found.isPresent() && found.get().equals(nearer), "The nearest orrery is chosen, got " + found);
        helper.assertTrue(OrreryPlacement.nearestOrrery(new BlockPos(0, 10, 0), pos -> pos.equals(near), 4, -4, 4, 2.0).isEmpty(),
                "An orrery beyond the near distance is not chosen");
        helper.assertTrue(OrreryPlacement.ringCounts(new BlockPos(4, 10, 0), pos -> pos.equals(new BlockPos(0, 10, 0))),
                "A ring four blocks away counts");
        helper.assertTrue(!OrreryPlacement.ringCounts(new BlockPos(5, 10, 0), pos -> pos.equals(new BlockPos(0, 10, 0))),
                "A ring five blocks away does not count");
        helper.assertTrue(OrreryPlacement.ringCounts(new BlockPos(0, 14, 0), pos -> pos.equals(new BlockPos(0, 10, 0))),
                "A ring four blocks above counts");
        helper.assertTrue(!OrreryPlacement.ringCounts(new BlockPos(0, 15, 0), pos -> pos.equals(new BlockPos(0, 10, 0))),
                "A ring five blocks above does not count");
        helper.succeed();
    }

    /**
     * The animation is a continuous function of time, periodic where it should be, offset per position, and the water clock progress eases
     * towards its target without jumps.
     */
    public static void animationIsSmoothAndPhased(GameTestHelper helper) {
        BlockPos first = new BlockPos(1, 2, 3);
        BlockPos second = new BlockPos(2, 2, 3);
        float phase = OrreryAnimation.phase(first);
        helper.assertTrue(phase >= 0.0F && phase < 1.0F, "The phase is in [0,1), got " + phase);
        helper.assertTrue(phase != OrreryAnimation.phase(second), "Neighbouring positions get different phases");

        assertNear(helper, OrreryAnimation.orreryBob(0.0, phase), OrreryAnimation.orreryBob(OrreryAnimation.ORRERY_BOB_SECONDS, phase),
                "The orrery bob repeats after four seconds");
        assertNear(helper, OrreryAnimation.ringBob(0.0, phase), OrreryAnimation.ringBob(OrreryAnimation.RING_BOB_SECONDS, phase),
                "The ring bob repeats after four seconds");
        assertNear(helper, OrreryAnimation.oscillate(OrreryAnimation.ORRERY_BOB_SECONDS - 1.0E-5, OrreryAnimation.ORRERY_BOB_SECONDS,
                phase, 0.1F), OrreryAnimation.oscillate(OrreryAnimation.ORRERY_BOB_SECONDS + 1.0E-5,
                OrreryAnimation.ORRERY_BOB_SECONDS, phase, 0.1F), "The bob is continuous across the period wrap");
        float normal = OrreryAnimation.spinDegrees(20.0F, 1.0, 0.0F) - OrreryAnimation.spinDegrees(20.0F, 0.0, 0.0F);
        assertNear(helper, normal, 20.0F, "A constant part turns its degrees per second");

        float factor = 1.0F;
        float firstEased = OrreryAnimation.easeSpinFactor(factor, true);
        helper.assertTrue(firstEased > factor && firstEased < OrreryAnimation.ACTIVE_SPIN_FACTOR,
                "Turning active eases the spin factor instead of jumping, got " + firstEased);
        for (int tick = 0; tick < 200; tick++) {
            factor = OrreryAnimation.easeSpinFactor(factor, true);
        }
        assertNear(helper, factor, OrreryAnimation.ACTIVE_SPIN_FACTOR, "The eased spin factor settles at the active speed");
        factor = OrreryAnimation.easeSpinFactor(factor, false);
        helper.assertTrue(factor > 1.0F && factor < OrreryAnimation.ACTIVE_SPIN_FACTOR,
                "Turning inactive eases the spin factor back down, got " + factor);
        for (int tick = 0; tick < 200; tick++) {
            factor = OrreryAnimation.easeSpinFactor(factor, false);
        }
        assertNear(helper, factor, 1.0F, "The eased spin factor settles at the normal speed");

        float advanced = OrreryAnimation.advanceSpinDegrees(0.0F, 20.0F, 1.0F);
        assertNear(helper, advanced, 1.0F, "One client tick advances by the degrees per tick");
        float wrapped = OrreryAnimation.advanceSpinDegrees(179.0F, 20.0F, 3.0F);
        helper.assertTrue(wrapped >= -180.0F && wrapped <= 180.0F,
                "The accumulated angle stays wrapped, got " + wrapped);
        float acrossWrap = OrreryAnimation.interpolateDegrees(179.0F, -179.0F, 0.5F);
        assertNear(helper, Math.abs(OrreryAnimation.wrapDegrees(acrossWrap - 180.0F)), 0.0F,
                "Interpolation takes the short arc across the wrap, got " + acrossWrap);
        assertNear(helper, OrreryAnimation.interpolateDegrees(10.0F, 20.0F, 0.25F), 12.5F,
                "Interpolation uses the partial tick");

        float progress = 0.0F;
        float eased = OrreryAnimation.easeProgress(progress, 1.0F);
        helper.assertTrue(eased > 0.0F && eased < 1.0F, "Water clock progress eases towards its target, got " + eased);
        for (int tick = 0; tick < 400; tick++) {
            eased = OrreryAnimation.easeProgress(eased, 1.0F);
        }
        assertNear(helper, eased, 1.0F, "Water clock progress settles at the target");
        float draining = OrreryAnimation.easeProgress(1.0F, 0.0F);
        helper.assertTrue(draining < 1.0F && draining > 0.0F, "Water clock progress drains smoothly, got " + draining);
        assertNear(helper, OrreryAnimation.WATER_CLOCK_RISE_PIXELS, 3.6F, "The water and float rise 3.6 pixels over the full rise");
        assertNear(helper, OrreryAnimation.WATER_CLOCK_GEAR_DEGREES, 190.0F, "The gear turns about 190 degrees over the full rise");
        helper.succeed();
    }

    private static ServerPlayer playerNear(GameTestHelper helper, BlockPos target, GameType gameType) {
        ServerPlayer player = MockPlayers.serverPlayer(helper, gameType);
        player.getAbilities().instabuild = gameType == GameType.CREATIVE;
        player.getAbilities().mayBuild = true;
        player.setPos(target.getX() + 0.5, target.getY(), target.getZ() + 2.5);
        player.setYRot(180.0F);
        return player;
    }

    /**
     * The server accepts a ghost placement on a sturdy floor through the block item path, consumes one item and faces the orrery.
     */
    public static void serverAcceptsGhostOnFloorAndFacesOrrery(GameTestHelper helper) {
        BlockPos relativeOrrery = new BlockPos(1, 4, 4);
        helper.setBlock(relativeOrrery, BlockRegistry.SCRIBAL_ORRERY.get());
        BlockPos target = helper.absolutePos(new BlockPos(4, 4, 4));
        helper.setBlock(new BlockPos(4, 3, 4), Blocks.STONE);
        helper.getLevel().setBlock(target, Blocks.AIR.defaultBlockState(), 3);
        ServerPlayer player = playerNear(helper, target, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.WATER_CLOCK.get(), 1));

        helper.assertTrue(OrreryPlacementServer.placeAt(player, target), "A free ghost spot above a sturdy floor is accepted");
        helper.assertBlockPresent(BlockRegistry.WATER_CLOCK.get(), new BlockPos(4, 4, 4));
        int expectedFacingX = helper.absolutePos(relativeOrrery).getX() - target.getX();
        int expectedFacingZ = helper.absolutePos(relativeOrrery).getZ() - target.getZ();
        Direction expected = Direction.getNearest(expectedFacingX, 0, expectedFacingZ, null);
        helper.assertTrue(helper.getBlockState(new BlockPos(4, 4, 4)).getValue(BlockStateProperties.HORIZONTAL_FACING) == expected,
                "The ghost-placed water clock faces the orrery, expected " + expected);
        helper.assertTrue(player.getMainHandItem().isEmpty(), "A successful placement consumes exactly one water clock, left "
                + player.getMainHandItem().getCount());
        helper.succeed();
    }

    /**
     * A water clock is refused without a sturdy floor below, in survival and creative, leaving the world and the item untouched.
     */
    public static void serverRefusesClockWithoutFloor(GameTestHelper helper) {
        BlockPos relativeOrrery = new BlockPos(1, 3, 4);
        helper.setBlock(relativeOrrery, BlockRegistry.SCRIBAL_ORRERY.get());
        BlockPos relativeTarget = new BlockPos(4, 4, 4);
        BlockPos target = helper.absolutePos(relativeTarget);
        helper.setBlock(new BlockPos(4, 3, 4), Blocks.AIR);
        helper.getLevel().setBlock(target, Blocks.AIR.defaultBlockState(), 3);
        ServerPlayer player = playerNear(helper, target, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.WATER_CLOCK.get(), 1));
        helper.assertTrue(!OrreryPlacementServer.placeAt(player, target), "A water clock without floor is refused");
        helper.assertBlockPresent(Blocks.AIR, relativeTarget);
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "A refused floorless placement keeps the water clock");

        ServerPlayer creative = playerNear(helper, target, GameType.CREATIVE);
        creative.getAbilities().instabuild = true;
        creative.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.WATER_CLOCK.get(), 1));
        helper.assertTrue(!OrreryPlacementServer.placeAt(creative, target), "A creative water clock without floor is refused too");
        helper.assertBlockPresent(Blocks.AIR, relativeTarget);
        helper.assertTrue(creative.getMainHandItem().getCount() == 1, "A refused creative floorless placement keeps the item");
        helper.succeed();
    }

    /**
     * Out of reach, occupied, wrong item, entity in the way and adventure mode are all refused, the world untouched and the item count exact.
     */
    public static void serverRefusesInvalidPlacements(GameTestHelper helper) {
        BlockPos relativeTarget = new BlockPos(4, 4, 4);
        BlockPos target = helper.absolutePos(relativeTarget);
        helper.setBlock(new BlockPos(4, 3, 4), Blocks.STONE);
        ServerPlayer player = playerNear(helper, target, GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.WATER_CLOCK.get(), 1));

        player.setPos(target.getX() + 0.5, target.getY(), target.getZ() + 12.5);
        helper.assertTrue(!OrreryPlacementServer.placeAt(player, target), "Out of reach is refused");
        helper.assertBlockPresent(Blocks.AIR, relativeTarget);
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "A refused out-of-reach placement keeps the water clock");
        player.setPos(target.getX() + 0.5, target.getY(), target.getZ() + 2.5);

        helper.setBlock(relativeTarget, Blocks.STONE);
        helper.assertTrue(!OrreryPlacementServer.placeAt(player, target), "An occupied position is refused");
        helper.assertBlockPresent(Blocks.STONE, relativeTarget);
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "A refused occupied placement keeps the water clock");
        helper.getLevel().setBlock(target, Blocks.AIR.defaultBlockState(), 3);

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND, 1));
        helper.assertTrue(!OrreryPlacementServer.placeAt(player, target), "The wrong item is refused");
        helper.assertBlockPresent(Blocks.AIR, relativeTarget);
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "A refused wrong item is untouched");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.WATER_CLOCK.get(), 1));

        helper.spawn(EntityType.ARMOR_STAND, relativeTarget);
        helper.assertTrue(!OrreryPlacementServer.placeAt(player, target), "An entity in the way refuses the water clock");
        helper.assertBlockPresent(Blocks.AIR, relativeTarget);
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "A refused entity-collision placement keeps the water clock");
        helper.killAllEntitiesOfClass(ArmorStand.class);

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.ASTROLABE_RING.get(), 1));
        helper.spawn(EntityType.ARMOR_STAND, relativeTarget);
        helper.assertTrue(!OrreryPlacementServer.placeAt(player, target), "An entity in the way refuses the ring");
        helper.assertBlockPresent(Blocks.AIR, relativeTarget);
        helper.assertTrue(player.getMainHandItem().getCount() == 1, "A refused entity-collision placement keeps the ring");
        helper.killAllEntitiesOfClass(ArmorStand.class);

        ServerPlayer adventurer = playerNear(helper, target, GameType.ADVENTURE);
        adventurer.getAbilities().mayBuild = false;
        adventurer.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.WATER_CLOCK.get(), 1));
        helper.assertTrue(!OrreryPlacementServer.placeAt(adventurer, target), "Adventure mode is refused");
        helper.assertBlockPresent(Blocks.AIR, relativeTarget);
        helper.assertTrue(adventurer.getMainHandItem().getCount() == 1, "A refused adventure placement keeps the water clock");
        helper.succeed();
    }

    /**
     * Offhand items place, a ring may float in mid-air, and a creative placement does not consume the water clock; a placement with no orrery
     * faces the player.
     */
    public static void serverOffhandAndCreative(GameTestHelper helper) {
        BlockPos relativeTarget = new BlockPos(4, 4, 4);
        BlockPos target = helper.absolutePos(relativeTarget);
        helper.setBlock(new BlockPos(4, 3, 4), Blocks.AIR);
        helper.getLevel().setBlock(target, Blocks.AIR.defaultBlockState(), 3);
        ServerPlayer survival = playerNear(helper, target, GameType.SURVIVAL);
        survival.setYRot(0.0F);
        survival.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        survival.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(ItemRegistry.ASTROLABE_RING.get(), 1));

        helper.assertTrue(OrreryPlacementServer.placeAt(survival, target), "The offhand ring is placed in mid-air");
        helper.assertBlockPresent(BlockRegistry.ASTROLABE_RING.get(), relativeTarget);
        helper.assertTrue(survival.getOffhandItem().isEmpty(), "The offhand ring is consumed once");
        helper.assertTrue(helper.getBlockState(relativeTarget).getValue(BlockStateProperties.HORIZONTAL_FACING) == Direction.NORTH,
                "A free placement faces the player, whose looking direction is south");
        survival.setPos(target.getX() + 0.5, target.getY(), target.getZ() + 12.5);

        BlockPos creativeRelative = new BlockPos(4, 4, 6);
        BlockPos creativeTarget = helper.absolutePos(creativeRelative);
        helper.setBlock(new BlockPos(4, 3, 6), Blocks.STONE);
        helper.getLevel().setBlock(creativeTarget, Blocks.AIR.defaultBlockState(), 3);
        ServerPlayer creative = playerNear(helper, creativeTarget, GameType.CREATIVE);
        creative.getAbilities().instabuild = true;
        creative.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ItemRegistry.WATER_CLOCK.get(), 1));
        helper.assertTrue(OrreryPlacementServer.placeAt(creative, creativeTarget), "A creative player places on a floor");
        helper.assertBlockPresent(BlockRegistry.WATER_CLOCK.get(), creativeRelative);
        helper.assertTrue(creative.getMainHandItem().getCount() == 1, "Creative keeps the water clock item count");
        helper.succeed();
    }
}
