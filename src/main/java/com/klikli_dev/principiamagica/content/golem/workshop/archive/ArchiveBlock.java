// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jspecify.annotations.Nullable;

/**
 * A block of the Slate Archive: either an {@link ArchiveSlateBlock} that holds items or the one {@link ArchiveIndexBlock} a wall is linked
 * by. Both are full cubes with a horizontal facing, the front facing the player in the model's north direction.
 * <p>
 * The shared blockstate flags describe the formed wall: {@link #FORMED} plus the frame sides as seen by the viewer, left and right and top
 * and bottom. A formed wall's frame is drawn from the flags of its edge blocks, and its frame has no collision beyond the cube.
 * <p>
 * Placing an archive block against an archive block takes over the clicked block's facing, so a wall can be extended block by block.
 * Structural changes are event-driven: {@link ArchiveWalls} recomputes walls when a block is placed or removed, never on a tick scan.
 */
public abstract class ArchiveBlock extends BaseEntityBlock {

    /**
     * Whether this block is part of a formed wall.
     */
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    public static final BooleanProperty FRAME_LEFT = BooleanProperty.create("frame_left");
    public static final BooleanProperty FRAME_RIGHT = BooleanProperty.create("frame_right");
    public static final BooleanProperty FRAME_TOP = BooleanProperty.create("frame_top");
    public static final BooleanProperty FRAME_BOTTOM = BooleanProperty.create("frame_bottom");

    protected ArchiveBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(FORMED, false)
                .setValue(FRAME_LEFT, false)
                .setValue(FRAME_RIGHT, false)
                .setValue(FRAME_TOP, false)
                .setValue(FRAME_BOTTOM, false));
    }

    @Override
    protected abstract MapCodec<? extends ArchiveBlock> codec();

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, FORMED, FRAME_LEFT, FRAME_RIGHT, FRAME_TOP, FRAME_BOTTOM);
    }

    /**
     * @return whether the state is one of the archive blocks, slate or index
     */
    public static boolean isArchive(BlockState state) {
        return state.getBlock() instanceof ArchiveBlock;
    }

    /**
     * @return whether the state is an archive block of the given facing
     */
    public static boolean isArchive(BlockState state, Direction facing) {
        return state.getBlock() instanceof ArchiveBlock && state.getValue(BlockStateProperties.HORIZONTAL_FACING) == facing;
    }

    /**
     * The front faces the player who places the block. A block placed against an archive block takes over that block's facing, so a wall
     * extends in one facing.
     */
    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getHorizontalDirection().getOpposite();
        BlockPos clicked = context.getClickedPos().relative(context.getClickedFace().getOpposite());
        BlockState clickedState = context.getLevel().getBlockState(clicked);
        if (clickedState.getBlock() instanceof ArchiveBlock) {
            facing = clickedState.getValue(BlockStateProperties.HORIZONTAL_FACING);
        }
        return this.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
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
     * Hidden faces between neighbouring archive blocks are culled while the blocks stay non-occluding so the niches are not darkened.
     */
    @Override
    protected boolean skipRendering(BlockState state, BlockState adjacentState, Direction side) {
        return adjacentState.getBlock() instanceof ArchiveBlock || super.skipRendering(state, adjacentState, side);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide() && level instanceof ServerLevel server
                && !(oldState.getBlock() == state.getBlock()
                && oldState.getValue(BlockStateProperties.HORIZONTAL_FACING) == state.getValue(BlockStateProperties.HORIZONTAL_FACING))) {
            ArchiveWalls.placed(server, pos, state);
        }
    }

    @Override
    protected void affectNeighborsAfterRemoval(BlockState state, ServerLevel level, BlockPos pos, boolean movedByPiston) {
        ArchiveWalls.removed(level, pos, state);
    }

    /**
     * Applies the given properties to the state at the position, if anything changes, with a client update only: the structural
     * recomputation is event-driven and must not recurse on visual state changes.
     *
     * @return whether the state changed
     */
    static boolean setVisualState(Level level, BlockPos pos, BlockState updated) {
        BlockState current = level.getBlockState(pos);
        if (current == updated) {
            return false;
        }
        if (current.getBlock() != updated.getBlock()) {
            return false;
        }
        return level.setBlock(pos, updated, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /**
     * @return the state with the shared formed and frame flags replaced
     */
    public static BlockState withForm(BlockState state, boolean formed, boolean left, boolean right, boolean top, boolean bottom) {
        return state.setValue(FORMED, formed)
                .setValue(FRAME_LEFT, formed && left)
                .setValue(FRAME_RIGHT, formed && right)
                .setValue(FRAME_TOP, formed && top)
                .setValue(FRAME_BOTTOM, formed && bottom);
    }
}
