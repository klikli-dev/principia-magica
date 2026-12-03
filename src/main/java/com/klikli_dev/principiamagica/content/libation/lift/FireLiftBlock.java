// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lift;

import com.klikli_dev.principiamagica.content.libation.LibationClientEffects;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlock;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlockEntity;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelConnectable;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelTopology;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelSide;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * The Fire Lift: a pump that lifts libation up a column of {@link FireRiserBlock}s and delivers it into the outlets of the column, see
 * {@link FireLiftBlockEntity}.
 * <p>
 * The front is the firebox, facing the placer. Channels connect into the other three sides, the inlets, and the network drains into the
 * lift like into an exit. The inlet of a side is a block state, set from the channel on that side, so the model follows the channel.
 */
public class FireLiftBlock extends BaseEntityBlock implements ChannelConnectable {
    public static final MapCodec<FireLiftBlock> CODEC = simpleCodec(FireLiftBlock::new);

    public static final BooleanProperty INLET_NORTH = BooleanProperty.create("inlet_north");
    public static final BooleanProperty INLET_EAST = BooleanProperty.create("inlet_east");
    public static final BooleanProperty INLET_SOUTH = BooleanProperty.create("inlet_south");
    public static final BooleanProperty INLET_WEST = BooleanProperty.create("inlet_west");

    public FireLiftBlock(BlockBehaviour.Properties properties) {
        super(properties);
        // Boolean properties take true from any() unless set, so every boolean is set here: an unlit lift with no inlets
        this.registerDefaultState(this.stateDefinition.any()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH)
                .setValue(BlockStateProperties.LIT, false)
                .setValue(INLET_NORTH, false)
                .setValue(INLET_EAST, false)
                .setValue(INLET_SOUTH, false)
                .setValue(INLET_WEST, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING, BlockStateProperties.LIT, INLET_NORTH, INLET_EAST, INLET_SOUTH, INLET_WEST);
    }

    /**
     * @return the property of the inlet on the side, the side is the horizontal direction from the lift to the channel.
     */
    public static BooleanProperty inletProperty(Direction side) {
        return switch (side) {
            case NORTH -> INLET_NORTH;
            case EAST -> INLET_EAST;
            case SOUTH -> INLET_SOUTH;
            case WEST -> INLET_WEST;
            default -> throw new IllegalArgumentException("Not a horizontal side: " + side);
        };
    }

    /**
     * The firebox faces the placer, so the front is the side opposite the player's look.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockState facing = this.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
        return connect(context.getLevel(), context.getClickedPos(), facing);
    }

    /**
     * The state the lift at pos takes from its neighbours: an inlet on each side that is not the firebox, where a channel connects into the lift.
     * The placement and the refresh both use it, so the lift is right from the first frame.
     */
    public static BlockState connect(Level level, BlockPos pos, BlockState state) {
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        BlockState connected = state;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState neighbour = level.getBlockState(pos.relative(side));
            boolean inlet = side != facing
                    && neighbour.getBlock() instanceof ChannelBlock
                    && neighbour.getValue(ChannelBlock.sideProperty(side.getOpposite())) == ChannelSide.CONNECTED;
            connected = connected.setValue(inletProperty(side), inlet);
        }
        return connected;
    }

    /**
     * Channels connect into the three sides that are not the firebox.
     */
    @Override
    public boolean connectsSide(BlockState state, Direction towardsChannel) {
        return towardsChannel != state.getValue(BlockStateProperties.HORIZONTAL_FACING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.block();
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState oldState, boolean movedByPiston) {
        if (!level.isClientSide()) {
            level.scheduleTick(pos, this, 1);
            FireLiftBlockEntity.invalidateColumn(level, pos);
        }
    }

    /**
     * A change of a neighbour may open or close an inlet, or change the column above, so the lift refreshes on the next tick.
     */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, @Nullable Orientation orientation, boolean movedByPiston) {
        if (!level.isClientSide()) {
            level.scheduleTick(pos, this, 1);
            FireLiftBlockEntity.invalidateColumn(level, pos);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        refresh(level, pos, state);
    }

    /**
     * Opens the inlets of the sides with a connected channel, and wakes those channels so the network drains into the lift.
     */
    private static void refresh(Level level, BlockPos pos, BlockState state) {
        BlockState updated = connect(level, pos, state);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (updated.getValue(inletProperty(side)) && level.getBlockEntity(pos.relative(side)) instanceof ChannelBlockEntity channel) {
                channel.wake();
            }
        }
        if (!updated.equals(state)) {
            level.setBlock(pos, updated, Block.UPDATE_ALL);
            ChannelTopology.changed();
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        return LibationUtils.useItemOn(level, pos, stack, player, hand);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        return LibationUtils.useWithoutItem(level, pos, player);
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FireLiftBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return LibationUtils.ticker(level, type, BlockEntityTypeRegistry.FIRE_LIFT.get(), FireLiftBlockEntity::tick, LibationClientEffects.get()::tickFireLift);
    }
}
