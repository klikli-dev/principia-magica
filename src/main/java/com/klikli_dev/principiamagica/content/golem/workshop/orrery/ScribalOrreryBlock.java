// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery;

import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCapacity;
import com.klikli_dev.principiamagica.content.golem.workshop.RotatedShapes;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPartHints;
import com.klikli_dev.principiamagica.content.pathing.PathingShapes;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * The scribal orrery: the clay slate library of the workshop. It is linked to the order board like a part, and a workshop with a loaded linked orrery
 * plans deeper and runs more orders in parallel through the water clocks and astrolabe rings around it, see {@link OrreryCapacity}. Golems do not use it. A
 * right-click tells its capacity. The base is modelled from the blockstate; the cores and rings that move are drawn by the client renderer.
 */
public class ScribalOrreryBlock extends BaseEntityBlock {

    public static final MapCodec<ScribalOrreryBlock> CODEC = simpleCodec(ScribalOrreryBlock::new);

    private static final double[][] BOXES = {
            {0, 0, 0, 16, 1, 16},
            {1, 1, 1, 15, 4, 15},
            {1, 4, 1, 3, 6, 3},
            {13, 4, 1, 15, 6, 3},
            {1, 4, 13, 3, 6, 15},
            {13, 4, 13, 15, 6, 15}
    };

    private static final Map<Direction, VoxelShape> SHAPES = RotatedShapes.horizontal(BOXES);

    public ScribalOrreryBlock(BlockBehaviour.Properties properties) {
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

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPES.get(state.getValue(BlockStateProperties.HORIZONTAL_FACING));
    }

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

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return WorkshopPartHints.use(level, pos, player, workshop -> {
            ServerLevel server = (ServerLevel) level;
            OrreryCapacity.Result result = ProductionCapacity.bestResult(server, workshop)
                    .orElseGet(() -> OrreryCapacity.evaluate(OrreryCapacity.Scan.EMPTY, 0));
            MutableComponent message = Component.translatable("message.principiamagica.workshop.part.orrery",
                    result.depth(), result.orders(), result.clocks(), result.rings(), result.mirroredPairs());
            if (result.depthCapped()) {
                message.append(" ").append(Component.translatable("message.principiamagica.workshop.part.orrery.depth_capped",
                        result.researchCap()));
            }
            return message;
        });
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new ScribalOrreryBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return createTickerHelper(type, BlockEntityTypeRegistry.SCRIBAL_ORRERY.get(), ScribalOrreryBlockEntity::tick);
    }
}
