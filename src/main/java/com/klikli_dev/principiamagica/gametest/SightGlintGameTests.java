// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.sight.SightGlintRule;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;

import java.util.Optional;

/**
 * GameTests of the cover rule of the Sight glint, see {@link SightGlintRule}: which suspicious blocks glint through how much cover, where the
 * glint is drawn, and which blocks the glint tag holds. The client scan is not tested here, it only calls the rule.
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

    private static void placeSuspiciousSand(GameTestHelper helper) {
        helper.setBlock(ORIGIN.below(), Blocks.STONE);
        helper.setBlock(ORIGIN, Blocks.SUSPICIOUS_SAND);
    }

    private static Optional<BlockPos> anchor(GameTestHelper helper) {
        return SightGlintRule.anchor(helper.getLevel(), helper.absolutePos(ORIGIN));
    }
}
