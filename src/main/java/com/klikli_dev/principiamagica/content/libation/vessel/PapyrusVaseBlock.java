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
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Papyrus Vase is the addition of the Sema Table's joins: a pool of one identical chain, see {@link VesselProperties#PAPYRUS_VASE}.
 */
public class PapyrusVaseBlock extends VesselBlock {
    public static final MapCodec<PapyrusVaseBlock> CODEC = simpleCodec(PapyrusVaseBlock::new);

    /**
     * Column, cord and the flared umbel, approximating the model.
     */
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(2, 0, 2, 14, 11, 14),
            Block.box(1, 11, 1, 15, 15, 15),
            Block.box(0, 15, 0, 16, 16, 16));

    public PapyrusVaseBlock(BlockBehaviour.Properties properties) {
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
        return BlockEntityTypeRegistry.PAPYRUS_VASE.get();
    }

    @Override
    protected VesselProperties vesselProperties() {
        return VesselProperties.PAPYRUS_VASE;
    }
}
