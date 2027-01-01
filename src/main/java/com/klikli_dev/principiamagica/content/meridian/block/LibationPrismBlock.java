// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.block;

import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.pathing.PathingShapes;
import net.minecraft.world.level.pathfinder.PathComputationType;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class LibationPrismBlock extends BaseEntityBlock {
    public static final MapCodec<LibationPrismBlock> CODEC = simpleCodec(LibationPrismBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(2, 0, 2, 14, 1, 14),
            Block.box(2.5, 1, 2.5, 13.5, 14, 13.5),
            Block.box(6.5, 14, 6.5, 9.5, 15.75, 9.5));

    private final VesselLimits limits;
    private final boolean electrum;

    public LibationPrismBlock(BlockBehaviour.Properties properties) {
        this(properties, VesselLimits.T2, false);
    }

    public LibationPrismBlock(BlockBehaviour.Properties properties, VesselLimits limits, boolean electrum) {
        super(properties);
        this.limits = limits;
        this.electrum = electrum;
    }

    public VesselLimits limits() {
        return this.limits;
    }

    public boolean isElectrum() {
        return this.electrum;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new LibationPrismBlockEntity(pos, state);
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !PathingShapes.isTallerThanStep(state) && super.isPathfindable(state, type);
    }
}
