// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.gauge;

import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.pathing.PathingShapes;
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
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.redstone.Orientation;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.EnumMap;
import java.util.Map;

/**
 * The Principle Gauge: a small brass gauge on a horizontal side of any {@link LibationContainer}, like the vessel
 * tap on a vessel. It faces away from its host and drops when the host is gone, see {@link PrincipleGaugeBlockEntity}
 * for what it reads.
 */
public class PrincipleGaugeBlock extends BaseEntityBlock {
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !PathingShapes.isTallerThanStep(state) && super.isPathfindable(state, type);
    }

    public static final MapCodec<PrincipleGaugeBlock> CODEC = simpleCodec(PrincipleGaugeBlock::new);

    private final Map<Direction, VoxelShape> shapes = new EnumMap<>(Direction.class);

    public PrincipleGaugeBlock(BlockBehaviour.Properties properties) {
        super(properties);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            this.shapes.put(facing, rotatedShape(this.northBounds(), facing));
        }
        this.registerDefaultState(this.stateDefinition.any().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    /**
     * @return the box {minX, minY, minZ, maxX, maxY, maxZ} of the gauge for a gauge facing north (its host to the
     * south). Must lie within its own cell.
     */
    protected double[] northBounds() {
        return new double[]{3, 3, 8, 13, 13, 16};
    }

    /**
     * Rotates the box of a north facing gauge to the facing, the same way the blockstate rotates the model.
     */
    private static VoxelShape rotatedShape(double[] bounds, Direction facing) {
        double minX = Double.MAX_VALUE;
        double minZ = Double.MAX_VALUE;
        double maxX = -Double.MAX_VALUE;
        double maxZ = -Double.MAX_VALUE;
        for (double x : new double[]{bounds[0], bounds[3]}) {
            for (double z : new double[]{bounds[2], bounds[5]}) {
                double dx = x - 8.0;
                double dz = z - 8.0;
                double rx = switch (facing) {
                    case EAST -> -dz;
                    case SOUTH -> -dx;
                    case WEST -> dz;
                    default -> dx;
                };
                double rz = switch (facing) {
                    case EAST -> dx;
                    case SOUTH -> -dz;
                    case WEST -> -dx;
                    default -> dz;
                };
                minX = Math.min(minX, 8.0 + rx);
                maxX = Math.max(maxX, 8.0 + rx);
                minZ = Math.min(minZ, 8.0 + rz);
                maxZ = Math.max(maxZ, 8.0 + rz);
            }
        }
        return Block.box(minX, bounds[1], minZ, maxX, bounds[4], maxZ);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return this.shapes.get(state.getValue(BlockStateProperties.HORIZONTAL_FACING));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BlockStateProperties.HORIZONTAL_FACING);
    }

    /**
     * The gauge must be placed on a horizontal side of a libation container.
     */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        Direction facing = context.getClickedFace();
        if (!facing.getAxis().isHorizontal()) {
            return null;
        }
        BlockPos host = context.getClickedPos().relative(facing.getOpposite());
        if (!(context.getLevel().getBlockEntity(host) instanceof LibationContainer)) {
            return null;
        }
        return this.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing);
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockPos host = pos.relative(state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite());
        return level.getBlockEntity(host) instanceof LibationContainer;
    }

    /**
     * Drops the gauge as an item once its host is gone.
     */
    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block neighborBlock, @Nullable Orientation orientation, boolean movedByPiston) {
        if (level.isClientSide()) {
            return;
        }
        if (!state.canSurvive(level, pos)) {
            level.destroyBlock(pos, true);
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PrincipleGaugeBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return LibationUtils.ticker(level, type, BlockEntityTypeRegistry.PRINCIPLE_GAUGE.get(), PrincipleGaugeBlockEntity::tick, null);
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
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return LibationUtils.comparatorSignal(level, pos);
    }
}
