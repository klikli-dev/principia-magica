// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.shelf;

import com.klikli_dev.principiamagica.content.pathing.PathingShapes;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/**
 * A tablet shelf: a part of a workshop that holds nine written Recipe Tablets. Its recipes are the ones the workshop's golems may craft, see
 * {@link com.klikli_dev.principiamagica.content.golem.workshop.Workshop}.
 * <p>
 * A right-click with a written tablet puts it on the shelf; a right-click with an empty hand takes the last one off. The {@link #TABLETS} property
 * is the count on the shelf, for the comparator and to keep the state in step with the contents; the tablets themselves are drawn by the block
 * entity renderer, see {@link com.klikli_dev.principiamagica.content.golem.workshop.shelf.client.TabletShelfRenderer}. A shelf is never a golem's
 * storage container, see {@link com.klikli_dev.principiamagica.content.golem.workshop.WorkshopParts#isPart}.
 */
public class TabletShelfBlock extends BaseEntityBlock {

    /**
     * The number of tablets on the shelf, 0 to 9.
     */
    public static final IntegerProperty TABLETS = IntegerProperty.create("tablets", 0, TabletShelfBlockEntity.SLOTS);

    public TabletShelfBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(TABLETS, 0));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(TabletShelfBlock::new);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, TABLETS);
    }

    /**
     * The front faces the player who places the shelf.
     */
    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    /**
     * The shelf is a thin plate against a wall: its back is eight sixteenths deep, the front side of the model faces the facing direction.
     */
    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(BlockStateProperties.HORIZONTAL_FACING)) {
            case SOUTH -> Block.box(0, 0, 0, 16, 16, 8);
            case WEST -> Block.box(8, 0, 0, 16, 16, 16);
            case EAST -> Block.box(0, 0, 0, 8, 16, 16);
            default -> Block.box(0, 0, 8, 16, 16, 16);
        };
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
     * The shelf is taller than a mob can step onto, so it is not open ground for vanilla pathing.
     */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !PathingShapes.isTallerThanStep(state) && super.isPathfindable(state, type);
    }

    /**
     * A written tablet goes onto the shelf, and the hand's tablet is used up by one. Other items pass on, so a right-click with them does nothing
     * here.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                          BlockHitResult hit) {
        if (!TabletShelfBlockEntity.holdsRecipe(stack)) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }

        if (level.getBlockEntity(pos) instanceof TabletShelfBlockEntity shelf) {
            if (level instanceof ServerLevel && shelf.addTablet(stack)) {
                stack.consume(1, player);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * An empty hand takes the last tablet off the shelf, into the hand if it can, otherwise to the player's inventory or the ground.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel && level.getBlockEntity(pos) instanceof TabletShelfBlockEntity shelf) {
            ItemStack taken = shelf.takeLastTablet();
            if (!taken.isEmpty()) {
                if (!player.getInventory().add(taken)) {
                    player.drop(taken, false);
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /**
     * The comparator reads how full the shelf is, as a container does.
     */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return AbstractContainerMenu.getRedstoneSignalFromBlockEntity(level.getBlockEntity(pos));
    }

    /**
     * Keeps the tablets count of the state in step with the shelf. The block update also flags the chunk, so the clients get the shelf's
     * contents through {@link TabletShelfBlockEntity#getUpdatePacket}. A swap that keeps the count sends the update too: with the same
     * count the state does not change, so {@link Level#setBlock} would send nothing, and the clients would keep the old tablets.
     *
     * @return true if an update was sent for the clients
     */
    public static boolean updateCount(Level level, BlockPos pos, TabletShelfBlockEntity shelf) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof TabletShelfBlock)) {
            return false;
        }
        BlockState updated = state.setValue(TABLETS, shelf.tabletCount());
        if (updated != state) {
            return level.setBlock(pos, updated, Block.UPDATE_ALL);
        }
        if (level instanceof ServerLevel) {
            level.sendBlockUpdated(pos, state, state, Block.UPDATE_CLIENTS);
            return true;
        }
        return false;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new TabletShelfBlockEntity(pos, state);
    }
}
