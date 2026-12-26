// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;

/**
 * Game tests for the planning desk: a low desk for the workshop's plans, with no block entity and no logic.
 */
public final class PlanningDeskGameTests {

    private static final BlockPos DESK = new BlockPos(2, 2, 2);

    private PlanningDeskGameTests() {
    }

    /**
     * The desk is one block with no block entity: it holds nothing and runs nothing.
     */
    public static void planningDeskHasNoBlockEntity(GameTestHelper helper) {
        helper.setBlock(DESK, BlockRegistry.PLANNING_DESK.get());
        helper.assertTrue(helper.getLevel().getBlockEntity(helper.absolutePos(DESK)) == null, "The planning desk has no block entity");
        helper.succeed();
    }

    /**
     * The desk is low: its tallest part, the raised tablet, stands no higher than ten sixteenths of a block.
     */
    public static void planningDeskIsLow(GameTestHelper helper) {
        helper.setBlock(DESK, BlockRegistry.PLANNING_DESK.get());
        double top = helper.getBlockState(DESK).getShape(helper.getLevel(), helper.absolutePos(DESK)).max(Direction.Axis.Y);
        helper.assertTrue(top <= 10.0 / 16.0 + 1.0E-6, "The desk stands no higher than ten sixteenths, it is " + top);
        helper.succeed();
    }

    /**
     * The desk turns with its facing: its long side runs across the front, so north it is wider along x and east it is wider along z.
     */
    public static void planningDeskTurnsWithItsFacing(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(DESK);
        helper.setBlock(DESK, BlockRegistry.PLANNING_DESK.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        AABB north = helper.getBlockState(DESK).getShape(helper.getLevel(), pos).bounds();
        helper.assertTrue(north.getXsize() > north.getZsize(), "A desk facing north is wider along x, it is " + north);

        helper.setBlock(DESK, BlockRegistry.PLANNING_DESK.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        AABB east = helper.getBlockState(DESK).getShape(helper.getLevel(), pos).bounds();
        helper.assertTrue(east.getZsize() > east.getXsize(), "A desk facing east is wider along z, it is " + east);
        helper.succeed();
    }
}
