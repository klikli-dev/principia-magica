// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.block;

import com.klikli_dev.principiamagica.content.pathing.PathingShapes;
import net.minecraft.world.level.pathfinder.PathComputationType;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class RelayMirrorBlock extends BaseEntityBlock {
    public static final float DEFAULT_SOLAR_LOSS = 0.04F;
    public static final float DEFAULT_LUNAR_LOSS = 0.10F;
    public static final MapCodec<RelayMirrorBlock> CODEC = simpleCodec(RelayMirrorBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(4, 0, 4, 12, 2, 12),
            Block.box(5, 2, 5, 11, 8, 11),
            Block.box(4.5, 8, 4.5, 11.5, 16, 11.5));

    private final float solarLoss;
    private final float lunarLoss;
    private final boolean electrum;

    public RelayMirrorBlock(BlockBehaviour.Properties properties) {
        this(properties, DEFAULT_SOLAR_LOSS, DEFAULT_LUNAR_LOSS, false);
    }

    public RelayMirrorBlock(BlockBehaviour.Properties properties, float solarLoss, float lunarLoss, boolean electrum) {
        super(properties);
        this.solarLoss = solarLoss;
        this.lunarLoss = lunarLoss;
        this.electrum = electrum;
    }

    public float solarLoss() {
        return this.solarLoss;
    }

    public float lunarLoss() {
        return this.lunarLoss;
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
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new RelayMirrorBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hitResult) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof RelayMirrorBlockEntity mirror) {
            mirror.onAimClicked(serverPlayer, player.isShiftKeyDown());
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !PathingShapes.isTallerThanStep(state) && super.isPathfindable(state, type);
    }
}
