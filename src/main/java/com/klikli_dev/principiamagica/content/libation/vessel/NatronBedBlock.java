// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The natron bed runs purification: its main tank is drained through a spout or a phial, and the byproduct it splits off settles into a
 * dregs jar set below it.
 */
public class NatronBedBlock extends VesselBlock {
    public static final MapCodec<NatronBedBlock> CODEC = simpleCodec(NatronBedBlock::new);

    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 7, 15);

    public NatronBedBlock(BlockBehaviour.Properties properties) {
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
    protected BlockEntityType<VesselBlockEntity> blockEntityType() {
        return BlockEntityTypeRegistry.NATRON_BED.get();
    }

    @Override
    protected VesselProperties vesselProperties() {
        return VesselProperties.NATRON_BED;
    }
}
