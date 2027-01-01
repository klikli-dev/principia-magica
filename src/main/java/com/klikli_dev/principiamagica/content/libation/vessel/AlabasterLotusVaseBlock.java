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
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Alabaster Lotus Vase is the T2 base pool of the Sema Table (6 links, x5 multiplicity, 8000 mB).
 */
public class AlabasterLotusVaseBlock extends VesselBlock {
    public static final MapCodec<AlabasterLotusVaseBlock> CODEC = simpleCodec(AlabasterLotusVaseBlock::new);

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(4, 0, 4, 12, 4, 12),
            Block.box(2, 4, 2, 14, 10, 14),
            Block.box(1, 10, 1, 15, 15, 15));

    public AlabasterLotusVaseBlock(BlockBehaviour.Properties properties) {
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
        return BlockEntityTypeRegistry.ALABASTER_LOTUS_VASE.get();
    }

    @Override
    protected VesselProperties vesselProperties() {
        return VesselProperties.ALABASTER_LOTUS_VASE;
    }
}
