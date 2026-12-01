// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.libation.LibationClientEffects;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Shared behaviour of the vessels: the Wabet Basin, Steeping Jar, Alembic, Natron Bed, Storage Jar and Dregs Jar. They hold a libation,
 * run their operation (if any) and drain it through an open spout. The spout is a separate vessel tap block placed beside the vessel.
 */
public abstract class VesselBlock extends BaseEntityBlock {

    protected VesselBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /**
     * @return the block entity type of this vessel.
     */
    protected abstract BlockEntityType<VesselBlockEntity> blockEntityType();

    /**
     * @return the properties that configure the vessel.
     */
    protected abstract VesselProperties vesselProperties();

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new VesselBlockEntity(this.blockEntityType(), pos, state, this.vesselProperties());
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return LibationUtils.ticker(level, type, this.blockEntityType(), VesselBlockEntity::tick, LibationClientEffects.get()::tickVessel);
    }

    @Override
    protected boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    protected int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos, Direction direction) {
        return LibationUtils.comparatorSignal(level, pos);
    }
}
