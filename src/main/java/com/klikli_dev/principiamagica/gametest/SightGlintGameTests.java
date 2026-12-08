// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.sight.SightGlintFrame;
import com.klikli_dev.principiamagica.content.sight.SightGlintRule;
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

    private static void placeSuspiciousSand(GameTestHelper helper) {
        helper.setBlock(ORIGIN.below(), Blocks.STONE);
        helper.setBlock(ORIGIN, Blocks.SUSPICIOUS_SAND);
    }

    private static Optional<BlockPos> anchor(GameTestHelper helper) {
        return SightGlintRule.anchor(helper.getLevel(), helper.absolutePos(ORIGIN));
    }
}
