// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.decor;

import com.klikli_dev.principiamagica.content.pathing.PathingShapes;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Locale;

/**
 * A decorative slate pillar. It connects vertically to the same block above and below: alone it is a single column, at the bottom a base, in the
 * middle a shaft and at the top a capital.
 */
public class SlatePillarBlock extends Block {

    public static final MapCodec<SlatePillarBlock> CODEC = simpleCodec(SlatePillarBlock::new);

    /**
     * How the pillar connects vertically.
     */
    public enum PillarPart implements StringRepresentable {
        SINGLE,
        BASE,
        SHAFT,
        CAPITAL;

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public static final EnumProperty<PillarPart> PART = EnumProperty.create("part", PillarPart.class);

    private static final VoxelShape BASE_SHAPE = Shapes.or(
            Block.box(0, 0, 0, 16, 2, 16),
            Block.box(1, 2, 1, 15, 3, 15),
            Block.box(2, 3, 2, 14, 4, 14),
            Block.box(3, 4, 3, 13, 16, 13));

    private static final VoxelShape SHAFT_SHAPE = Block.box(3, 0, 3, 13, 16, 13);

    private static final VoxelShape CAPITAL_SHAPE = Shapes.or(
            Block.box(3, 0, 3, 13, 10, 13),
            Block.box(2, 10, 2, 14, 11, 14),
            Block.box(1, 11, 1, 15, 14, 15),
            Block.box(0, 14, 0, 16, 16, 16));

    private static final VoxelShape SINGLE_SHAPE = Shapes.or(
            Block.box(0, 0, 0, 16, 2, 16),
            Block.box(1, 2, 1, 15, 3, 15),
            Block.box(2, 3, 2, 14, 4, 14),
            Block.box(3, 4, 3, 13, 10, 13),
            Block.box(2, 10, 2, 14, 11, 14),
            Block.box(1, 11, 1, 15, 14, 15),
            Block.box(0, 14, 0, 16, 16, 16));

    public SlatePillarBlock(BlockBehaviour.Properties properties) {
        super(properties);
        this.registerDefaultState(this.stateDefinition.any().setValue(PART, PillarPart.SINGLE));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PART);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return this.updatePart(this.defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks, BlockPos pos, Direction direction,
                                     BlockPos neighborPos, BlockState neighborState, RandomSource random) {
        if (direction.getAxis() == Direction.Axis.Y) {
            return this.updatePart(state, level, pos);
        }
        return super.updateShape(state, level, ticks, pos, direction, neighborPos, neighborState, random);
    }

    private BlockState updatePart(BlockState state, LevelReader level, BlockPos pos) {
        boolean below = level.getBlockState(pos.below()).getBlock() instanceof SlatePillarBlock;
        boolean above = level.getBlockState(pos.above()).getBlock() instanceof SlatePillarBlock;
        PillarPart part = below ? (above ? PillarPart.SHAFT : PillarPart.CAPITAL)
                : (above ? PillarPart.BASE : PillarPart.SINGLE);
        return state.setValue(PART, part);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return switch (state.getValue(PART)) {
            case SINGLE -> SINGLE_SHAPE;
            case BASE -> BASE_SHAPE;
            case SHAFT -> SHAFT_SHAPE;
            case CAPITAL -> CAPITAL_SHAPE;
        };
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !PathingShapes.isTallerThanStep(state) && super.isPathfindable(state, type);
    }
}
