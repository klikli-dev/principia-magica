// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.desk;

import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPartHints;
import com.klikli_dev.principiamagica.content.pathing.PathingShapes;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * A planning desk: a low desk of the workshop, where the plans are laid out. It is one block with no block entity: a workshop with a linked desk
 * plans orders with more steps, see {@link Productions#depthOf}, and each further desk gives it another large order at a time, see
 * {@link Productions#placesOf}. Golems do not use it. Using it tells both numbers. The front faces the player who places it.
 */
public class PlanningDeskBlock extends Block {

    /**
     * The shapes for each horizontal facing, rotated from the model, which is modelled for north with its front at north.
     */
    private static final Map<Direction, VoxelShape> SHAPES = new EnumMap<>(Direction.class);

    /**
     * The boxes of the model, as x1, y1, z1, x2, y2, z2 in sixteenths, for north.
     */
    private static final double[][] BOXES = {
            {0, 7, 1, 16, 8, 16},
            {1, 6, 2, 15, 7, 3},
            {13, 0, 2, 15, 6, 15},
            {1, 0, 2, 3, 6, 15},
            {13, 6, 3, 15, 7, 15},
            {1, 6, 3, 3, 7, 15},
            {3, 0, 13, 13, 7, 15},
            {3, 0, 3, 13, 1, 13},
            {7, 1, 3, 9, 7, 13},
            {9, 1, 4, 13, 3, 6},
            {3, 1, 4, 7, 5, 7},
            {8, 8, 7, 14, 9, 12},
            {2, 8, 9, 6, 9, 13},
            {2, 9, 9, 6, 10, 13},
            {2, 8, 2, 5, 8, 5},
    };

    static {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            VoxelShape shape = Shapes.empty();
            for (double[] box : BOXES) {
                shape = Shapes.or(shape, rotated(facing, box));
            }
            SHAPES.put(facing, shape);
        }
    }

    public PlanningDeskBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return simpleCodec(PlanningDeskBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return WorkshopPartHints.use(level, pos, player, workshop -> {
            ServerLevel server = (ServerLevel) level;
            return Component.translatable("message.principiamagica.workshop.part.desk", Productions.depthOf(server, workshop),
                    Productions.placesOf(server, workshop));
        });
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(BlockStateProperties.HORIZONTAL_FACING));
    }

    /**
     * The tallest part of the desk is higher than a mob steps, so it is not open ground for vanilla pathing, as the tablet shelf is not.
     */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !PathingShapes.isTallerThanStep(state) && super.isPathfindable(state, type);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(BlockStateProperties.HORIZONTAL_FACING, rotation.rotate(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(BlockStateProperties.HORIZONTAL_FACING)));
    }

    /**
     * Turns a box modelled for north to the facing. North keeps it; east, south and west turn it clockwise around the block's centre, so the front
     * moves with the facing.
     */
    private static VoxelShape rotated(Direction facing, double[] box) {
        double[] xs = {box[0], box[3]};
        double[] zs = {box[2], box[5]};
        double minX = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double minZ = Double.MAX_VALUE;
        double maxZ = -Double.MAX_VALUE;
        for (double x : xs) {
            for (double z : zs) {
                double[] point = turn(facing, x, z);
                minX = Math.min(minX, point[0]);
                maxX = Math.max(maxX, point[0]);
                minZ = Math.min(minZ, point[1]);
                maxZ = Math.max(maxZ, point[1]);
            }
        }
        return Block.box(minX, box[1], minZ, maxX, box[4], maxZ);
    }

    private static double[] turn(Direction facing, double x, double z) {
        return switch (facing) {
            case EAST -> new double[]{16 - z, x};
            case SOUTH -> new double[]{16 - x, 16 - z};
            case WEST -> new double[]{z, 16 - x};
            default -> new double[]{x, z};
        };
    }
}
