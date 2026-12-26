// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.silo;

import com.klikli_dev.principiamagica.content.pathing.PathingShapes;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * A silo: a store of items for the workshop, two blocks high, like a door. The lower half holds the {@link SiloBlockEntity} with the contents; the
 * upper half is only its other half and holds no block entity.
 * <p>
 * Placing needs both spaces, and breaking either half breaks the silo as a whole: the lower half drops the silo item once, its contents drop once,
 * and in creative the contents still drop without the item. An explosion and a piston behave as they do for any block with contents: the contents
 * go with the lower half, and nothing is duplicated.
 * <p>
 * The {@link #FILL} property is the fill step, see {@link SiloContents#fillStep}, kept the same on both halves. The silo has no item capability,
 * no menu and no hopper access: nothing takes items out of it, and nothing puts items in except the workshop's own code.
 */
public class SiloBlock extends BaseEntityBlock {

    /**
     * Whether the block is the lower or the upper half of the silo.
     */
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    /**
     * The fill step of the silo, 0 to 4, see {@link SiloContents#fillStep}. Both halves hold the same step.
     */
    public static final IntegerProperty FILL = IntegerProperty.create("fill", 0, 4);

    /**
     * The shape of the lower half: a foot as wide as the block, and the body above it, see the model of the silo.
     */
    private static final VoxelShape LOWER_SHAPE = Shapes.or(Block.box(0, 0, 0, 16, 2, 16), Block.box(1, 2, 1, 15, 16, 15));

    /**
     * The shape of the upper half: the body rising in steps, which ends at 15 of the 16 up the block.
     */
    private static final VoxelShape UPPER_SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 4, 15),
            Block.box(2, 4, 2, 14, 8, 14),
            Block.box(3, 8, 3, 13, 11, 13),
            Block.box(4, 11, 4, 12, 13, 12),
            Block.box(5, 13, 5, 11, 15, 11));

    private final SiloTier tier;

    public SiloBlock(BlockBehaviour.Properties properties, SiloTier tier) {
        super(properties);
        this.tier = tier;
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(HALF, DoubleBlockHalf.LOWER)
                .setValue(FILL, 0));
    }

    /**
     * @return the tier of the silo, which sets how many items it holds
     */
    public SiloTier tier() {
        return this.tier;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return simpleCodec(properties -> new SiloBlock(properties, this.tier));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, HALF, FILL);
    }

    /**
     * The front faces the player who places the silo. Placing needs the space above the lower half, so the silo is placed only where both halves fit.
     *
     * @return the lower half's state, or null if the space above is not free
     */
    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos pos = context.getClickedPos();
        Level level = context.getLevel();
        if (pos.getY() < level.getMaxY() && level.getBlockState(pos.above()).canBeReplaced(context)) {
            return this.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite())
                    .setValue(HALF, DoubleBlockHalf.LOWER);
        }
        return null;
    }

    /**
     * The upper half is placed with the lower one.
     */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity by, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER_SHAPE : UPPER_SHAPE;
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
     * The lower half needs a solid block below it, and the upper half needs the lower half under it, as a door does.
     */
    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos below = pos.below();
        BlockState belowState = level.getBlockState(below);
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? belowState.isFaceSturdy(level, below, Direction.UP) : belowState.is(this);
    }

    /**
     * The other half stays while it is there, and goes when the one it belongs to is gone. A lower half with nothing under it goes too.
     */
    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        DoubleBlockHalf half = state.getValue(HALF);
        if (direction.getAxis() != Direction.Axis.Y || half == DoubleBlockHalf.LOWER != (direction == Direction.UP)) {
            return half == DoubleBlockHalf.LOWER && direction == Direction.DOWN && !state.canSurvive(level, pos)
                    ? Blocks.AIR.defaultBlockState()
                    : super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
        }
        return neighborState.is(this) && neighborState.getValue(HALF) != half ? state : Blocks.AIR.defaultBlockState();
    }

    /**
     * Breaking the upper half breaks the lower one too, as a door does: the lower half is broken with its drops, so the silo item drops once and the
     * contents drop with the lower half's block entity. In creative no silo item drops, and the contents still do.
     */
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
     * Using the silo with an empty hand tells the player what it holds. A held item is not used on it: the item goes on as it would without a silo.
     */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer serverPlayer) {
            BlockPos lower = lowerOf(state, pos);
            if (level.getBlockEntity(lower) instanceof SiloBlockEntity silo) {
                for (Component line : silo.describe(server)) {
                    serverPlayer.sendSystemMessage(line);
                }
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        return InteractionResult.PASS;
    }

    /**
     * The silo is taller than a mob can step onto, so it is not open ground for vanilla pathing, as the tablet shelf is not.
     */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !PathingShapes.isTallerThanStep(state) && super.isPathfindable(state, type);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    /**
     * The comparator reads the silo from either half: the reading is the lower half's block entity's.
     */
    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        if (level.getBlockEntity(lowerOf(state, pos)) instanceof SiloBlockEntity silo) {
            return SiloContents.comparatorSignal(silo.used(), silo.tier().capacity());
        }
        return 0;
    }

    /**
     * Sets the fill step on both halves, if it changed: nothing is written when the step stays the same.
     *
     * @param lower the position of the lower half
     * @param step  the fill step, see {@link SiloContents#fillStep}
     */
    public static void updateFill(Level level, BlockPos lower, int step) {
        BlockState state = level.getBlockState(lower);
        if (!(state.getBlock() instanceof SiloBlock) || state.getValue(HALF) != DoubleBlockHalf.LOWER || state.getValue(FILL) == step) {
            return;
        }
        level.setBlock(lower, state.setValue(FILL, step), Block.UPDATE_ALL);
        BlockPos upper = lower.above();
        BlockState upperState = level.getBlockState(upper);
        if (upperState.getBlock() instanceof SiloBlock && upperState.getValue(HALF) == DoubleBlockHalf.UPPER) {
            level.setBlock(upper, upperState.setValue(FILL, step), Block.UPDATE_ALL);
        }
    }

    /**
     * @return the position of the lower half of the silo the state at pos belongs to
     */
    public static BlockPos lowerOf(BlockState state, BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? pos : pos.below();
    }

    /**
     * Only the lower half holds a block entity: the contents live there, and the upper half is only its other half.
     */
    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new SiloBlockEntity(pos, state) : null;
    }
}
