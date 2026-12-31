// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.trough;

import com.klikli_dev.principiamagica.content.pathing.PathingShapes;
import net.minecraft.world.level.pathfinder.PathComputationType;
import com.klikli_dev.principiamagica.content.libation.LibationClientEffects;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.spout.SpoutBlock;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * The imbuing trough (Anointing Basin): a 1×2 vertical assembly. The lower half holds the carved catch-basin, raised central cradle,
 * and {@link ImbuingTroughBlockEntity}; the upper half holds the brass pouring arch/crane curving over the elevated item.
 * <p>
 * Each side of the lower half has a property that is true while a libation spout sits on that side, so the wall there has its notch
 * for the spout. Clicking, reading comparator output, or piping into either half delegates to the lower half.
 */
public class ImbuingTroughBlock extends BaseEntityBlock {
    public static final MapCodec<ImbuingTroughBlock> CODEC = simpleCodec(ImbuingTroughBlock::new);

    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final BooleanProperty SPOUT_NORTH = BooleanProperty.create("spout_north");
    public static final BooleanProperty SPOUT_EAST = BooleanProperty.create("spout_east");
    public static final BooleanProperty SPOUT_SOUTH = BooleanProperty.create("spout_south");
    public static final BooleanProperty SPOUT_WEST = BooleanProperty.create("spout_west");

    /**
     * The lower half modelled facing north: foot, basin, lotus cradle and the ibis body on the rear perch. Turned to the facing
     * the same way as the blockstate's model rotation.
     */
    private static final Map<Direction, VoxelShape> LOWER_SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.box(0, 0, 0, 16, 1, 16),
            Block.box(0.5, 1, 0.5, 15.5, 7, 15.5),
            Block.box(4.5, 1, 4.5, 11.5, 11.2, 11.5),
            Block.box(5.25, 6.9, 11.5, 10.75, 16, 15.5)));
    /**
     * The upper half modelled facing north: the ibis neck, head, beak and crown. Turned to the facing the same way as the
     * blockstate's model rotation.
     */
    private static final Map<Direction, VoxelShape> UPPER_SHAPES = Shapes.rotateHorizontal(Shapes.or(
            Block.box(6.25, 0, 12.25, 9.75, 10.4, 15.25),
            Block.box(4.9, 9, 7.2, 11.1, 16, 15)));

    public ImbuingTroughBlock(BlockBehaviour.Properties properties) {
        super(properties);
        // Every side is set explicitly: a boolean property without a value would take true
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(HALF, DoubleBlockHalf.LOWER)
                .setValue(FACING, Direction.NORTH)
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
     * @return the position of the lower half of the trough that {@code state} at {@code pos} belongs to.
     */
    public static BlockPos lowerOf(BlockState state, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
    }

    /**
     * Places both halves of the trough cleanly for tests and helpers.
     */
    public static void place(Level level, BlockPos lowerPos, Direction facing) {
        BlockState base = BlockRegistry.IMBUING_TROUGH.get().defaultBlockState()
                .setValue(FACING, facing);
        BlockState lower = withSpouts(base.setValue(HALF, DoubleBlockHalf.LOWER), level, lowerPos);
        BlockState upper = base.setValue(HALF, DoubleBlockHalf.UPPER);
        level.setBlock(lowerPos, lower, Block.UPDATE_ALL);
        level.setBlock(lowerPos.above(), upper, Block.UPDATE_ALL);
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
        builder.add(HALF, FACING, SPOUT_NORTH, SPOUT_EAST, SPOUT_SOUTH, SPOUT_WEST);
    }

    /**
     * The trough takes the spouts that are next to its lower half as it is placed, and requires free space above for the pouring arch.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() >= level.getMaxY() || !level.getBlockState(pos.above()).canBeReplaced(context)) {
            return null;
        }
        return withSpouts(this.defaultBlockState()
                .setValue(HALF, DoubleBlockHalf.LOWER)
                .setValue(FACING, context.getHorizontalDirection().getOpposite()), level, pos);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        BlockState upper = this.defaultBlockState()
                .setValue(HALF, DoubleBlockHalf.UPPER)
                .setValue(FACING, state.getValue(FACING));
        level.setBlock(pos.above(), upper, Block.UPDATE_ALL);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        if (state.getValue(HALF) == DoubleBlockHalf.LOWER) {
            return true;
        }
        BlockState below = level.getBlockState(pos.below());
        return below.is(this) && below.getValue(HALF) == DoubleBlockHalf.LOWER;
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (direction.getAxis() == Direction.Axis.Y && (half == DoubleBlockHalf.LOWER) == (direction == Direction.UP)) {
            return neighborState.is(this) && neighborState.getValue(HALF) != half ? state : Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide() && state.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos lower = pos.below();
            BlockState lowerState = level.getBlockState(lower);
            if (lowerState.is(this) && lowerState.getValue(HALF) == DoubleBlockHalf.LOWER) {
                boolean drops = !player.preventsBlockDrops() && player.hasCorrectToolForDrops(lowerState);
                level.destroyBlock(lower, drops);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /**
     * A spout placed or removed next to the lower half changes the notch on its side.
     */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, @Nullable Orientation orientation, boolean movedByPiston) {
        if (level.isClientSide() || state.getValue(HALF) != DoubleBlockHalf.LOWER) {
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
        return LibationUtils.comparatorSignal(level, lowerOf(state, pos));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        Map<Direction, VoxelShape> shapes = state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER_SHAPES : UPPER_SHAPES;
        return shapes.get(state.getValue(FACING));
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new ImbuingTroughBlockEntity(pos, state) : null;
    }

    @Override
    public @Nullable <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (state.getValue(HALF) != DoubleBlockHalf.LOWER) {
            return null;
        }
        return LibationUtils.ticker(level, type, BlockEntityTypeRegistry.IMBUING_TROUGH.get(), ImbuingTroughBlockEntity::tick,
                LibationClientEffects.get()::tickTrough);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        return LibationUtils.useItemOn(level, lowerOf(state, pos), stack, player, hand);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return LibationUtils.useWithoutItem(level, lowerOf(state, pos), player);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !PathingShapes.isTallerThanStep(state) && super.isPathfindable(state, type);
    }
}
