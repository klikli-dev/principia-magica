// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.soil;

import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Farmland tilled from {@link BlackEarthBlock}. It never dries out and never reverts from trampling: its moisture
 * stays at the maximum and {@link #fallOn} does nothing, so crops on it keep the moist growth bonus. On top of that,
 * each random tick has a one-in-three chance to grow the crop above it one more stage.
 * <p>
 * It counts as farmland for crops through the {@code minecraft:supports_crops} and {@code minecraft:grows_crops}
 * tags, see the block tags provider: {@link CropBlock#mayPlaceOn} reads the first, its growth speed the second, and
 * both read the moisture property cloned here from vanilla farmland. This block extends {@link Block} rather than
 * farmland, whose codec cannot be narrowed to a subclass.
 */
public class BlackEarthFarmlandBlock extends Block {
    public static final MapCodec<BlackEarthFarmlandBlock> CODEC = simpleCodec(BlackEarthFarmlandBlock::new);

    public static final IntegerProperty MOISTURE = BlockStateProperties.MOISTURE;
    public static final int MAX_MOISTURE = 7;

    private static final VoxelShape SHAPE = Block.column(16.0, 0.0, 15.0);

    public BlackEarthFarmlandBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(MOISTURE, MAX_MOISTURE));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(MOISTURE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected boolean useShapeForLightOcclusion(BlockState state) {
        return true;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return false;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        BlockState aboveState = level.getBlockState(pos.above());
        return !aboveState.isSolid() || level.getBlockState(pos.above()).is(BlockTags.MAINTAINS_FARMLAND);
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction directionToNeighbour, BlockPos neighbourPos, BlockState neighbourState, RandomSource random) {
        if (directionToNeighbour == Direction.UP && !state.canSurvive(level, pos)) {
            ticks.scheduleTick(pos, this, 1);
        }
        return super.updateShape(state, level, ticks, pos, directionToNeighbour, neighbourPos, neighbourState, random);
    }

    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return !this.defaultBlockState().canSurvive(context.getLevel(), context.getClickedPos())
                ? BlockRegistry.BLACK_EARTH.get().defaultBlockState()
                : super.getStateForPlacement(context);
    }

    /**
     * A solid block above ends the farmland, but back into black earth, not dirt.
     */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.canSurvive(level, pos)) {
            turnToBlackEarth(state, level, pos);
        }
    }

    private static void turnToBlackEarth(BlockState state, Level level, BlockPos pos) {
        BlockState newState = pushEntitiesUp(state, BlockRegistry.BLACK_EARTH.get().defaultBlockState(), level, pos);
        level.setBlockAndUpdate(pos, newState);
        level.gameEvent(GameEvent.BLOCK_CHANGE, pos, GameEvent.Context.of(null, newState));
    }

    /**
     * Stays moist forever, and gives the crop above an extra growth chance of one in three per random tick.
     */
    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(MOISTURE) != MAX_MOISTURE) {
            level.setBlock(pos, state.setValue(MOISTURE, MAX_MOISTURE), 2);
        }
        if (random.nextInt(3) != 0) {
            return;
        }
        BlockPos above = pos.above();
        BlockState cropState = level.getBlockState(above);
        if (cropState.getBlock() instanceof CropBlock crop) {
            if (!crop.isMaxAge(cropState)) {
                level.setBlock(above, crop.getStateForAge(crop.getAge(cropState) + 1), 2);
            }
        } else if (cropState.getBlock() instanceof BonemealableBlock bonemealable
                && bonemealable.isValidBonemealTarget(level, above, cropState)
                && bonemealable.isBonemealSuccess(level, random, above, cropState)) {
            bonemealable.performBonemeal(level, random, above, cropState);
        }
    }

    /**
     * Never reverts from trampling: falling on it does nothing, unlike plain farmland.
     */
    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
        // Deliberately empty: black earth farmland is never trampled back to black earth.
    }
}
