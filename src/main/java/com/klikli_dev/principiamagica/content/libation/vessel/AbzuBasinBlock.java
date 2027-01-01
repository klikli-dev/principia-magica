// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.meridian.optics.SkyLightKind;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Abzu Basin reconciles Marrow and unites dark exalted principles when fed by a directed Lunar beam.
 */
public class AbzuBasinBlock extends VesselBlock {
    public static final MapCodec<AbzuBasinBlock> CODEC = simpleCodec(AbzuBasinBlock::new);

    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 12, 15);

    public AbzuBasinBlock(BlockBehaviour.Properties properties) {
        super(properties);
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
    protected BlockEntityType<? extends VesselBlockEntity> blockEntityType() {
        return BlockEntityTypeRegistry.ABZU_BASIN.get();
    }

    @Override
    protected VesselProperties vesselProperties() {
        return VesselProperties.ABZU_BASIN;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new BeamVesselBlockEntity(this.blockEntityType(), pos, state, this.vesselProperties(), SkyLightKind.LUNAR);
    }
}
