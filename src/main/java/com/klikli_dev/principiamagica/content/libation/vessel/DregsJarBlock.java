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
 * The dregs jar catches the byproduct of a separating machine set above it, see {@link VesselBlockEntity}. Otherwise it is a plain
 * storage vessel: it holds a libation unchanged and runs no operation.
 */
public class DregsJarBlock extends VesselBlock {
    public static final MapCodec<DregsJarBlock> CODEC = simpleCodec(DregsJarBlock::new);

    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 11, 15);

    public DregsJarBlock(BlockBehaviour.Properties properties) {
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
        return BlockEntityTypeRegistry.DREGS_JAR.get();
    }

    @Override
    protected VesselProperties vesselProperties() {
        return VesselProperties.DREGS_JAR;
    }
}
