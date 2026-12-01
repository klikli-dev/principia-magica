// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.channel;

import com.klikli_dev.principiamagica.content.libation.LibationClientEffects;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The stone trough that carries a libation down a staircase, see {@link ChannelBlockEntity}. Its model flows north, and it is placed
 * flowing away from the player. The spout of the model is left out of the collision.
 */
public class ChannelBlock extends BaseEntityBlock {
    public static final MapCodec<ChannelBlock> CODEC = simpleCodec(ChannelBlock::new);

    /**
     * The trough of a channel that flows north or south: x 3 to 13 and z 0 to 16, five pixels high.
     */
    private static final VoxelShape SHAPE_NORTH_SOUTH = Block.box(3, 0, 0, 13, 5, 16);
    /**
     * The trough of a channel that flows east or west, the same trough rotated.
     */
    private static final VoxelShape SHAPE_EAST_WEST = Block.box(0, 0, 3, 16, 5, 13);

    public ChannelBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    /**
     * The channel flows away from the player who places it. A channel is refused where its spout would overlap another channel on the same
     * level, see {@link #overlapsChannel}: the placement fails and the item is not used up.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection();
        BlockPos pos = context.getClickedPos();
        if (overlapsChannel(context.getLevel(), pos, facing)) {
            return null;
        }
        return this.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
    }

    /**
     * A channel at pos facing the direction would overlap another channel on the same level, in two cases. Its own spout reaches into the
     * block in front of it, and that block is a channel. Or a channel beside it has its spout reaching into pos. The spout overhangs
     * into the neighbouring cell, so the models would overlap, and a channel only ever flows one forward and one down, so the spout has no
     * function there. Channels above or below, and side by side, are fine.
     */
    private static boolean overlapsChannel(Level level, BlockPos pos, Direction facing) {
        if (level.getBlockState(pos.relative(facing)).getBlock() instanceof ChannelBlock) {
            return true;
        }
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos neighbour = pos.relative(side);
            BlockState state = level.getBlockState(neighbour);
            if (state.getBlock() instanceof ChannelBlock && neighbour.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING)).equals(pos)) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(BlockStateProperties.HORIZONTAL_FACING)) {
            case EAST, WEST -> SHAPE_EAST_WEST;
            default -> SHAPE_NORTH_SOUTH;
        };
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ChannelBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return LibationUtils.ticker(level, type, BlockEntityTypeRegistry.LIBATION_CHANNEL.get(), ChannelBlockEntity::tick, LibationClientEffects.get()::tickChannel);
    }
}
