// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.sema;

import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlock;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselProperties;
import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The Sema Table joins the Lotus Vase and the Papyrus Vase beside it, see {@link SemaTableBlockEntity}.
 */
public class SemaTableBlock extends VesselBlock {
    public static final MapCodec<SemaTableBlock> CODEC = simpleCodec(SemaTableBlock::new);

    /**
     * Plinth, core and the rim around the basin, approximating the model.
     */
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 2, 15),
            Block.box(2, 2, 2, 14, 10, 14),
            Block.box(1, 10, 1, 15, 12, 15));

    public SemaTableBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SemaTableBlockEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected BlockEntityType<VesselBlockEntity> blockEntityType() {
        return BlockEntityTypeRegistry.SEMA_TABLE.get();
    }

    @Override
    protected VesselProperties vesselProperties() {
        return VesselProperties.SEMA_TABLE;
    }
}
