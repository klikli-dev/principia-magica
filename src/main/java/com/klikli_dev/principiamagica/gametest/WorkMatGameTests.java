// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workplace.WorkReservations;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

import java.util.UUID;

/**
 * Game tests for the work mat: a flat place for one golem, with its front along its facing.
 */
public final class WorkMatGameTests {

    private static final BlockPos MAT = new BlockPos(2, 2, 2);

    private WorkMatGameTests() {
    }

    /**
     * A golem walks onto the mat, so it is no taller than a sixteenth of a block.
     */
    public static void workMatIsFlatAndWalkable(GameTestHelper helper) {
        helper.setBlock(MAT, BlockRegistry.WORK_MAT.get());
        BlockState state = helper.getBlockState(MAT);
        VoxelShape shape = state.getShape(helper.getLevel(), helper.absolutePos(MAT));
        helper.assertTrue(shape.max(Direction.Axis.Y) <= 1.0 / 16.0 + 1.0E-6,
                "The mat is a sixteenth of a block high, it is " + shape.max(Direction.Axis.Y));
        helper.succeed();
    }

    /**
     * The mat is long along its front: a mat facing east is as long along x as across z, the other way round for north.
     */
    public static void workMatLongSideFollowsItsFacing(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(MAT);
        helper.setBlock(MAT, BlockRegistry.WORK_MAT.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
        AABB north = helper.getBlockState(MAT).getShape(helper.getLevel(), pos).bounds();
        helper.assertTrue(north.getXsize() > north.getZsize(), "A mat facing north is wider along x, it is " + north);

        helper.setBlock(MAT, BlockRegistry.WORK_MAT.get().defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        AABB east = helper.getBlockState(MAT).getShape(helper.getLevel(), pos).bounds();
        helper.assertTrue(east.getZsize() > east.getXsize(), "A mat facing east is wider along z, it is " + east);
        helper.succeed();
    }

    /**
     * One golem holds a mat at a time: a second golem cannot claim it until the first lets go, the same claim as for every work position.
     */
    public static void workMatSeatIsHeldByOneGolem(GameTestHelper helper) {
        helper.setBlock(MAT, BlockRegistry.WORK_MAT.get());
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(MAT);
        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();

        helper.assertTrue(WorkReservations.tryReserve(level, pos, first, 100), "The first golem should claim the mat");
        helper.assertTrue(!WorkReservations.tryReserve(level, pos, second, 100), "The second golem should not claim a held mat");
        WorkReservations.release(level, pos, first);
        helper.assertTrue(WorkReservations.tryReserve(level, pos, second, 100), "The mat should be claimable after its golem lets go");
        helper.succeed();
    }
}
