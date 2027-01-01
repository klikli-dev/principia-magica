// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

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
 * The Fermenting Vat flips the first link of a chain into its opposite and emits Isfet.
 */
public class FermentingVatBlock extends VesselBlock {
    public static final MapCodec<FermentingVatBlock> CODEC = simpleCodec(FermentingVatBlock::new);

    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 14, 15);

    public FermentingVatBlock(BlockBehaviour.Properties properties) {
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
        return BlockEntityTypeRegistry.FERMENTING_VAT.get();
    }

    @Override
    protected VesselProperties vesselProperties() {
        return VesselProperties.FERMENTING_VAT;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FermentingVatBlockEntity(this.blockEntityType(), pos, state, this.vesselProperties());
    }
}
