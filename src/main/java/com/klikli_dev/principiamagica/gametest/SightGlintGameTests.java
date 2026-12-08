// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.sight.SightGlintFrame;
import com.klikli_dev.principiamagica.content.sight.SightGlintRule;
import com.klikli_dev.principiamagica.content.sight.SightSparkleShell;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

/**
 * GameTests of the Sight glint: the cover rule, see {@link SightGlintRule}: which suspicious blocks glint through how much cover, where the
 * glint is drawn, and which blocks the glint tag holds; and the geometry of the glint frame, see {@link SightGlintFrame}. The client scan and
 * the drawing are not tested here, they only call the rule and the geometry.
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
     * The frame has the twelve edges of a cube, each joining two neighbouring corners, and no edge twice. The first eight edges form a closed
     * loop, so the pulse runs around the frame.
     */
    public static void glintFrameTracesTheCubeEdges(GameTestHelper helper) {
        Set<Integer> seen = new HashSet<>();
        for (int edge = 0; edge < SightGlintFrame.EDGE_COUNT; edge++) {
            helper.assertTrue(SightGlintFrame.isCubeEdge(edge), "Frame edge " + edge + " should join two neighbouring corners");
            int low = Math.min(SightGlintFrame.startCorner(edge), SightGlintFrame.endCorner(edge));
            int high = Math.max(SightGlintFrame.startCorner(edge), SightGlintFrame.endCorner(edge));
            helper.assertTrue(seen.add(low * 8 + high), "Frame edge " + edge + " should not repeat an earlier edge");
        }
        helper.assertTrue(SightGlintFrame.EDGE_COUNT == 12, "A cube frame should have twelve edges, got " + SightGlintFrame.EDGE_COUNT);
        for (int edge = 0; edge < 8; edge++) {
            int next = (edge + 1) % 8;
            helper.assertTrue(SightGlintFrame.endCorner(edge) == SightGlintFrame.startCorner(next),
                    "Frame edge " + edge + " should end where edge " + next + " starts, so the first eight edges form a loop");
        }
        helper.succeed();
    }

    /**
     * The loop phase of a block is in [0, 1), the same for the same block, and it differs between neighbouring blocks.
     */
    public static void glintLoopPhaseIsUnitRangeAndVariesPerBlock(GameTestHelper helper) {
        Set<Float> phases = new HashSet<>();
        for (int x = 0; x < 2; x++) {
            for (int y = 0; y < 2; y++) {
                for (int z = 0; z < 2; z++) {
                    BlockPos pos = ORIGIN.offset(x, y, z);
                    float phase = SightGlintFrame.loopPhase(pos);
                    helper.assertTrue(phase >= 0.0F && phase < 1.0F, "Loop phase should be in [0, 1), got " + phase);
                    helper.assertTrue(phase == SightGlintFrame.loopPhase(pos), "Loop phase should be the same for the same block");
                    phases.add(phase);
                }
            }
        }
        helper.assertTrue(phases.size() > 1, "Neighbouring blocks should not all share one loop phase");
        helper.succeed();
    }

    /**
     * The edge phase runs from the loop phase at the first corner to one more at the last corner, and it is continuous from one edge to the next.
     */
    public static void glintEdgePhaseRunsOnceAroundTheFrame(GameTestHelper helper) {
        float loop = 0.25F;
        helper.assertTrue(Math.abs(SightGlintFrame.edgePhase(loop, 0, 0.0F) - loop) < 1.0E-6F, "The first corner should have the loop phase");
        helper.assertTrue(Math.abs(SightGlintFrame.edgePhase(loop, SightGlintFrame.EDGE_COUNT - 1, 1.0F) - (loop + 1.0F)) < 1.0E-6F,
                "The last corner should have the loop phase plus one");
        for (int edge = 0; edge < SightGlintFrame.EDGE_COUNT - 1; edge++) {
            helper.assertTrue(SightGlintFrame.edgePhase(loop, edge, 1.0F) == SightGlintFrame.edgePhase(loop, edge + 1, 0.0F),
                    "The phase should be continuous from edge " + edge + " to edge " + (edge + 1));
        }
        helper.succeed();
    }

    /**
     * Every slot of the sparkle shell sits on the shell: just outside one face of the block, at the face offset, and within the inflated block
     * across the face. Over a long run every one of the six faces is used.
     */
    public static void sparkleSlotsSitJustOutsideTheShell(GameTestHelper helper) {
        SightSparkleShell shell = new SightSparkleShell(ORIGIN);
        Set<Integer> faces = new HashSet<>();
        for (int tick = 0; tick < 300; tick++) {
            for (int slot = 0; slot < SightSparkleShell.SLOT_COUNT; slot++) {
                int faceAxes = 0;
                for (int axis = 0; axis < 3; axis++) {
                    double value = shell.position(slot, axis);
                    if (Math.abs(value + SightSparkleShell.FACE_OFFSET) < EPSILON || Math.abs(value - (1.0D + SightSparkleShell.FACE_OFFSET)) < EPSILON) {
                        faceAxes++;
                        faces.add(axis * 2 + (value > 0.5D ? 1 : 0));
                    } else {
                        helper.assertTrue(value >= -SightSparkleShell.INFLATE - EPSILON && value <= 1.0D + SightSparkleShell.INFLATE + EPSILON,
                                "Slot " + slot + " should lie within the inflated block across its face, got " + value + " on axis " + axis);
                    }
                }
                helper.assertTrue(faceAxes == 1, "Slot " + slot + " should sit just outside exactly one face, at tick " + tick);
            }
            shell.tick();
        }
        helper.assertTrue(faces.size() == 6, "Slots should spread over all six faces, got " + faces.size());
        helper.succeed();
    }

    /**
     * The same block always gets the same shell, so the pattern is stable when the player looks away and back, and a neighbouring block differs.
     */
    public static void sparkleShellIsDeterministicPerBlock(GameTestHelper helper) {
        SightSparkleShell first = new SightSparkleShell(ORIGIN);
        SightSparkleShell again = new SightSparkleShell(ORIGIN);
        SightSparkleShell neighbour = new SightSparkleShell(ORIGIN.east());
        boolean neighbourDiffers = false;
        for (int tick = 0; tick < 200; tick++) {
            for (int slot = 0; slot < SightSparkleShell.SLOT_COUNT; slot++) {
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
        helper.assertTrue(neighbourDiffers, "A neighbouring block should not have the same shell");
        helper.succeed();
    }

    /**
     * The slots start at ages spread across their lives, so they do not twinkle in unison. Each life is two to three seconds, a slot respawns
     * when its life ends, and it keeps respawning, so the shell loops. A respawned slot moves to a new point.
     */
    public static void sparkleSlotsStaggerAndLoop(GameTestHelper helper) {
        SightSparkleShell shell = new SightSparkleShell(ORIGIN);
        Set<Integer> startAges = new HashSet<>();
        float[] startPositions = new float[SightSparkleShell.SLOT_COUNT * 3];
        for (int slot = 0; slot < SightSparkleShell.SLOT_COUNT; slot++) {
            startAges.add(shell.age(slot));
            for (int axis = 0; axis < 3; axis++) {
                startPositions[slot * 3 + axis] = shell.position(slot, axis);
            }
        }
        helper.assertTrue(startAges.size() >= SightSparkleShell.SLOT_COUNT / 2,
                "The slots should start at spread ages, got " + startAges.size() + " distinct ages");

        for (int tick = 0; tick < 200; tick++) {
            shell.tick();
            for (int slot = 0; slot < SightSparkleShell.SLOT_COUNT; slot++) {
                helper.assertTrue(shell.life(slot) >= SightSparkleShell.LIFE_MIN_TICKS
                                && shell.life(slot) < SightSparkleShell.LIFE_MIN_TICKS + SightSparkleShell.LIFE_SPAN_TICKS,
                        "A slot life should be two to three seconds, got " + shell.life(slot));
                helper.assertTrue(shell.age(slot) >= 0 && shell.age(slot) < shell.life(slot),
                        "A slot age should stay within its life, got " + shell.age(slot) + " of " + shell.life(slot));
            }
        }

        int moved = 0;
        for (int slot = 0; slot < SightSparkleShell.SLOT_COUNT; slot++) {
            helper.assertTrue(shell.cycle(slot) >= 2, "Each slot should respawn at least twice in 200 ticks, got " + shell.cycle(slot));
            for (int axis = 0; axis < 3; axis++) {
                if (shell.position(slot, axis) != startPositions[slot * 3 + axis]) {
                    moved++;
                    break;
                }
            }
        }
        helper.assertTrue(moved >= SightSparkleShell.SLOT_COUNT / 2, "Respawned slots should move to new points, only " + moved + " moved");
        helper.succeed();
    }

    /**
     * A slot twinkles in a triangle over its life, from nothing to full and back, and swells in a sine. It drifts up only a little over its life.
     */
    public static void sparkleEnvelopeTwinklesInAndOut(GameTestHelper helper) {
        assertNear(helper, SightSparkleShell.envelope(0.0F), 0.0F, "The envelope should start at nothing");
        assertNear(helper, SightSparkleShell.envelope(0.25F), 0.5F, "The envelope should be half way up a quarter in");
        assertNear(helper, SightSparkleShell.envelope(0.5F), 1.0F, "The envelope should peak half way through the life");
        assertNear(helper, SightSparkleShell.envelope(1.0F), 0.0F, "The envelope should end at nothing");
        assertNear(helper, SightSparkleShell.swell(0.0F), 0.0F, "The swell should start at its base");
        assertNear(helper, SightSparkleShell.swell(0.5F), 1.0F, "The swell should peak half way through the life");
        assertNear(helper, SightSparkleShell.swell(1.0F), 0.0F, "The swell should end at its base");
        assertNear(helper, SightSparkleShell.rise(1.0F), SightSparkleShell.RISE, "A slot should rise its full rise over its life");
        helper.assertTrue(SightSparkleShell.RISE <= 0.05F, "The rise should be slight, got " + SightSparkleShell.RISE);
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
}
