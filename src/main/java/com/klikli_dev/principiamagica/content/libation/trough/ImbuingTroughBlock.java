// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.trough;

import com.klikli_dev.principiamagica.content.libation.LibationClientEffects;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.spout.SpoutBlock;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The imbuing trough. Each side has a property that is true while a libation spout sits on that side, so the wall there has its notch
 * for the spout. The properties follow the spouts: they are set when the trough is placed and again when a neighbour changes.
 */
public class ImbuingTroughBlock extends BaseEntityBlock {
    public static final MapCodec<ImbuingTroughBlock> CODEC = simpleCodec(ImbuingTroughBlock::new);

    public static final BooleanProperty SPOUT_NORTH = BooleanProperty.create("spout_north");
    public static final BooleanProperty SPOUT_EAST = BooleanProperty.create("spout_east");
    public static final BooleanProperty SPOUT_SOUTH = BooleanProperty.create("spout_south");
    public static final BooleanProperty SPOUT_WEST = BooleanProperty.create("spout_west");

    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 7, 15);

    public ImbuingTroughBlock(BlockBehaviour.Properties properties) {
        super(properties);
        // Every side is set explicitly: a boolean property without a value would take true
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(SPOUT_NORTH, false)
                .setValue(SPOUT_EAST, false)
                .setValue(SPOUT_SOUTH, false)
                .setValue(SPOUT_WEST, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    /**
     * @return the property that is true while a spout sits on the side of the trough.
     */
    public static BooleanProperty spoutProperty(Direction side) {
        return switch (side) {
            case NORTH -> SPOUT_NORTH;
            case EAST -> SPOUT_EAST;
            case SOUTH -> SPOUT_SOUTH;
            case WEST -> SPOUT_WEST;
            default -> throw new IllegalArgumentException("Not a horizontal side: " + side);
        };
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SPOUT_NORTH, SPOUT_EAST, SPOUT_SOUTH, SPOUT_WEST);
    }

    /**
     * The trough takes the spouts that are next to it as it is placed, so its walls are right from the first frame.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return withSpouts(this.defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    /**
     * A spout placed or removed next to the trough changes the notch on its side.
     */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, @Nullable Orientation orientation, boolean movedByPiston) {
        if (level.isClientSide()) {
            return;
        }
        BlockState updated = withSpouts(state, level, pos);
        if (!updated.equals(state)) {
            level.setBlock(pos, updated, Block.UPDATE_ALL);
        }
    }

    /**
     * @return the state with each side set to whether a spout on that side faces the trough.
     */
    private static BlockState withSpouts(BlockState state, BlockGetter level, BlockPos pos) {
        BlockState result = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            result = result.setValue(spoutProperty(side), hasSpout(level, pos, side));
        }
        return result;
    }

    /**
     * @return true if a spout stands in the cell on the side and faces away from the trough, which is how a spout on that side is placed.
     */
    private static boolean hasSpout(BlockGetter level, BlockPos pos, Direction side) {
        BlockState spout = level.getBlockState(pos.relative(side));
        return spout.getBlock() instanceof SpoutBlock && spout.getValue(BlockStateProperties.HORIZONTAL_FACING) == side;
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return LibationUtils.comparatorSignal(level, pos);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ImbuingTroughBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return LibationUtils.ticker(level, type, BlockEntityTypeRegistry.IMBUING_TROUGH.get(), ImbuingTroughBlockEntity::tick,
                LibationClientEffects.get()::tickTrough);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        return LibationUtils.useItemOn(level, pos, stack, player, hand);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return LibationUtils.useWithoutItem(level, pos, player);
    }
}
