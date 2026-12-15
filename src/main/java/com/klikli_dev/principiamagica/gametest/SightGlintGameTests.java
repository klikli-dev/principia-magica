// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.sight.SightGlintRule;
import com.klikli_dev.principiamagica.content.sight.SightSparkles;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * GameTests of the Sight glint: the cover rule, see {@link SightGlintRule}: which suspicious blocks glint through how much cover, where the
 * glint is drawn, and which blocks the glint tag holds; and the sparkles, see {@link SightSparkles}: where its slots sit, that they are the same
 * for the same block, that they stagger and loop, and the twinkle envelope. The client scan and the drawing are not tested here, they only call
 * the rule and the sparkles.
 */
public final class SightGlintGameTests {

    /**
     * The suspicious block. It stands on a stone floor one block below, and the cover is stacked above it.
     */
    private static final BlockPos ORIGIN = new BlockPos(3, 2, 3);

    /**
     * The tolerance of the float checks.
     */
    private static final double EPSILON = 1.0E-5D;

    private SightGlintGameTests() {
    }

    /**
     * A suspicious block with nothing above it glints at the air directly above.
     */
    public static void exposedSuspiciousBlockGlintsAboveItself(GameTestHelper helper) {
        placeSuspiciousSand(helper);
        helper.assertTrue(anchor(helper).equals(Optional.of(helper.absolutePos(ORIGIN.above()))),
                "An exposed suspicious block should glint at the air directly above it, got " + anchor(helper));
        helper.succeed();
    }

    /**
     * One and two blocks of cover still glint, and the glint sits on the surface above the cover.
     */
    public static void oneAndTwoBlocksOfCoverGlintOnTheSurface(GameTestHelper helper) {
        placeSuspiciousSand(helper);
        helper.setBlock(ORIGIN.above(), Blocks.STONE);
        helper.assertTrue(anchor(helper).equals(Optional.of(helper.absolutePos(ORIGIN.above(2)))),
                "One block of cover should glint on the surface above it, got " + anchor(helper));

        helper.setBlock(ORIGIN.above(2), Blocks.STONE);
        helper.assertTrue(anchor(helper).equals(Optional.of(helper.absolutePos(ORIGIN.above(3)))),
                "Two blocks of cover should glint on the surface above them, got " + anchor(helper));
        helper.succeed();
    }

    /**
     * Three blocks of cover do not glint: the block is too deep under the ground.
     */
    public static void threeBlocksOfCoverDoNotGlint(GameTestHelper helper) {
        placeSuspiciousSand(helper);
        helper.setBlock(ORIGIN.above(), Blocks.STONE);
        helper.setBlock(ORIGIN.above(2), Blocks.STONE);
        helper.setBlock(ORIGIN.above(3), Blocks.STONE);
        helper.assertTrue(anchor(helper).isEmpty(), "Three blocks of cover should not glint, got " + anchor(helper));
        helper.succeed();
    }

    /**
     * A block that is not suspicious never glints, even with nothing above it.
     */
    public static void plainBlockNeverGlints(GameTestHelper helper) {
        helper.setBlock(ORIGIN, Blocks.STONE);
        helper.assertTrue(anchor(helper).isEmpty(), "A plain stone block should not glint, got " + anchor(helper));
        helper.succeed();
    }

    /**
     * The glint tag holds suspicious sand and gravel, and no plain block, so a datapack can name more blocks in it.
     */
    public static void glintTagHoldsSuspiciousSandAndGravel(GameTestHelper helper) {
        helper.assertTrue(Blocks.SUSPICIOUS_SAND.defaultBlockState().is(SightGlintRule.GLINTS), "Suspicious sand should be in the glint tag");
        helper.assertTrue(Blocks.SUSPICIOUS_GRAVEL.defaultBlockState().is(SightGlintRule.GLINTS), "Suspicious gravel should be in the glint tag");
        helper.assertTrue(!Blocks.STONE.defaultBlockState().is(SightGlintRule.GLINTS), "Stone should not be in the glint tag");
        helper.succeed();
    }

    /**
     * The budgeted section scan finds a suspicious block on each side of a section boundary, in sections mixed with stone
     * and air, when driven in small steps that stop mid-section. A scan over unloaded and air-only sections finds nothing.
     */
    public static void glintScanFindsSuspiciousAcrossMixedSections(GameTestHelper helper) {
        BlockPos base = helper.absolutePos(ORIGIN);
        int boundaryX = ((base.getX() >> 4) + 1) << 4;
        BlockPos centre = new BlockPos(boundaryX, base.getY(), base.getZ());
        BlockPos left = new BlockPos(boundaryX - 1, base.getY(), base.getZ());
        BlockPos right = new BlockPos(boundaryX + 1, base.getY(), base.getZ());
        helper.setBlock(relativeTo(helper, left.below()), Blocks.STONE);
        helper.setBlock(relativeTo(helper, right.below()), Blocks.STONE);
        helper.setBlock(relativeTo(helper, left), Blocks.SUSPICIOUS_SAND);
        helper.setBlock(relativeTo(helper, right), Blocks.SUSPICIOUS_GRAVEL);
        helper.setBlock(relativeTo(helper, left.above()), Blocks.AIR);
        helper.setBlock(relativeTo(helper, right.above()), Blocks.AIR);

        List<BlockPos> found = new ArrayList<>();
        SightGlintRule.Scanner scanner = new SightGlintRule.Scanner(centre, 4);
        SightGlintRule.Visitor visitor = (pos, glints) -> {
            if (glints) {
                found.add(pos.immutable());
            }
        };
        int guard = 0;
        while (!scanner.advance(helper.getLevel(), 7, visitor) && guard++ < 100000) {
            // Small budgets resume the same section on the next call.
        }
        helper.assertTrue(found.contains(left), "The suspicious sand in the left section should be found, got " + found);
        helper.assertTrue(found.contains(right), "The suspicious gravel in the right section should be found, got " + found);
        helper.assertTrue(!found.contains(left.below()), "Stone in a mixed section should never glint, got " + found);
        helper.assertTrue(!found.contains(right.below()), "Stone in a mixed section should never glint, got " + found);

        List<BlockPos> far = SightGlintRule.find(helper.getLevel(), centre.offset(64, 0, 0), 4);
        helper.assertTrue(far.isEmpty(), "A scan over unloaded and air-only sections should find nothing, got " + far);
        helper.succeed();
    }

    /**
     * Every slot of the sparkles sits in the cube at the centre of the block: within {@link SightSparkles#CUBE_HALF_EXTENT} of the centre on each
     * axis. Its drawn height adds at most the rise, so the top of the cube plus the rise is the highest a sparkle is drawn.
     */
    public static void sparkleSlotsSitInTheCube(GameTestHelper helper) {
        SightSparkles sparkles = new SightSparkles(ORIGIN);
        double low = SightSparkles.CENTRE - SightSparkles.CUBE_HALF_EXTENT;
        double high = SightSparkles.CENTRE + SightSparkles.CUBE_HALF_EXTENT;
        for (int tick = 0; tick < 300; tick++) {
            for (int slot = 0; slot < SightSparkles.SLOT_COUNT; slot++) {
                for (int axis = 0; axis < 3; axis++) {
                    double value = sparkles.position(slot, axis);
                    helper.assertTrue(value >= low - EPSILON && value <= high + EPSILON,
                            "Slot " + slot + " should lie within the cube on axis " + axis + ", got " + value + " at tick " + tick);
                }
                double drawn = sparkles.position(slot, 1) + SightSparkles.rise(1.0F);
                helper.assertTrue(drawn <= high + SightSparkles.RISE + EPSILON,
                        "Slot " + slot + " should end at most just above the cube, got " + drawn + " at tick " + tick);
            }
            sparkles.tick();
        }
        helper.succeed();
    }

    /**
     * The same block always gets the same sparkles, so the pattern is stable when the player looks away and back, and a neighbouring block differs.
     */
    public static void sparkleSlotsAreDeterministicPerBlock(GameTestHelper helper) {
        SightSparkles first = new SightSparkles(ORIGIN);
        SightSparkles again = new SightSparkles(ORIGIN);
        SightSparkles neighbour = new SightSparkles(ORIGIN.east());
        boolean neighbourDiffers = false;
        for (int tick = 0; tick < 200; tick++) {
            for (int slot = 0; slot < SightSparkles.SLOT_COUNT; slot++) {
                for (int axis = 0; axis < 3; axis++) {
                    helper.assertTrue(first.position(slot, axis) == again.position(slot, axis),
                            "The same block should have the same slot " + slot + " at tick " + tick);
                    neighbourDiffers |= first.position(slot, axis) != neighbour.position(slot, axis);
                }
            }
            first.tick();
            again.tick();
            neighbour.tick();
        }
        helper.assertTrue(neighbourDiffers, "A neighbouring block should not have the same sparkles");
        helper.succeed();
    }

    /**
     * The slots start at ages spread across their lives, so they do not twinkle in unison. Each life is two to three seconds, a slot respawns
     * when its life ends, and it keeps respawning, so the sparkles loop. A respawned slot moves to a new point.
     */
    public static void sparkleSlotsStaggerAndLoop(GameTestHelper helper) {
        SightSparkles sparkles = new SightSparkles(ORIGIN);
        Set<Integer> startAges = new HashSet<>();
        float[] startPositions = new float[SightSparkles.SLOT_COUNT * 3];
        for (int slot = 0; slot < SightSparkles.SLOT_COUNT; slot++) {
            startAges.add(sparkles.age(slot));
            for (int axis = 0; axis < 3; axis++) {
                startPositions[slot * 3 + axis] = sparkles.position(slot, axis);
            }
        }
        helper.assertTrue(startAges.size() >= SightSparkles.SLOT_COUNT / 2,
                "The slots should start at spread ages, got " + startAges.size() + " distinct ages");

        for (int tick = 0; tick < 200; tick++) {
            sparkles.tick();
            for (int slot = 0; slot < SightSparkles.SLOT_COUNT; slot++) {
                helper.assertTrue(sparkles.life(slot) >= SightSparkles.LIFE_MIN_TICKS
                                && sparkles.life(slot) < SightSparkles.LIFE_MIN_TICKS + SightSparkles.LIFE_SPAN_TICKS,
                        "A slot life should be two to three seconds, got " + sparkles.life(slot));
                helper.assertTrue(sparkles.age(slot) >= 0 && sparkles.age(slot) < sparkles.life(slot),
                        "A slot age should stay within its life, got " + sparkles.age(slot) + " of " + sparkles.life(slot));
            }
        }

        int moved = 0;
        for (int slot = 0; slot < SightSparkles.SLOT_COUNT; slot++) {
            helper.assertTrue(sparkles.cycle(slot) >= 2, "Each slot should respawn at least twice in 200 ticks, got " + sparkles.cycle(slot));
            for (int axis = 0; axis < 3; axis++) {
                if (sparkles.position(slot, axis) != startPositions[slot * 3 + axis]) {
                    moved++;
                    break;
                }
            }
        }
        helper.assertTrue(moved >= SightSparkles.SLOT_COUNT / 2, "Respawned slots should move to new points, only " + moved + " moved");
        helper.succeed();
    }

    /**
     * A slot twinkles in a triangle over its life, from nothing to full and back, and swells in a sine. It drifts up only a little over its life.
     */
    public static void sparkleEnvelopeTwinklesInAndOut(GameTestHelper helper) {
        assertNear(helper, SightSparkles.envelope(0.0F), 0.0F, "The envelope should start at nothing");
        assertNear(helper, SightSparkles.envelope(0.25F), 0.5F, "The envelope should be half way up a quarter in");
        assertNear(helper, SightSparkles.envelope(0.5F), 1.0F, "The envelope should peak half way through the life");
        assertNear(helper, SightSparkles.envelope(1.0F), 0.0F, "The envelope should end at nothing");
        assertNear(helper, SightSparkles.swell(0.0F), 0.0F, "The swell should start at its base");
        assertNear(helper, SightSparkles.swell(0.5F), 1.0F, "The swell should peak half way through the life");
        assertNear(helper, SightSparkles.swell(1.0F), 0.0F, "The swell should end at its base");
        assertNear(helper, SightSparkles.rise(1.0F), SightSparkles.RISE, "A slot should rise its full rise over its life");
        helper.assertTrue(SightSparkles.RISE <= 0.05F, "The rise should be slight, got " + SightSparkles.RISE);
        helper.succeed();
    }

    private static void assertNear(GameTestHelper helper, float actual, float expected, String message) {
        helper.assertTrue(Math.abs(actual - expected) < EPSILON, message + ", got " + actual + " instead of " + expected);
    }

    private static void placeSuspiciousSand(GameTestHelper helper) {
        helper.setBlock(ORIGIN.below(), Blocks.STONE);
        helper.setBlock(ORIGIN, Blocks.SUSPICIOUS_SAND);
    }

    private static Optional<BlockPos> anchor(GameTestHelper helper) {
        return SightGlintRule.anchor(helper.getLevel(), helper.absolutePos(ORIGIN));
    }

    /**
     * The position relative to the test structure of an absolute position, for placing blocks across a section boundary.
     */
    private static BlockPos relativeTo(GameTestHelper helper, BlockPos absolute) {
        BlockPos origin = helper.absolutePos(BlockPos.ZERO);
        return new BlockPos(absolute.getX() - origin.getX(), absolute.getY() - origin.getY(), absolute.getZ() - origin.getZ());
    }
}
