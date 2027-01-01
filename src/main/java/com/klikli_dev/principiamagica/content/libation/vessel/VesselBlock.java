// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.libation.LibationClientEffects;
import com.klikli_dev.principiamagica.content.libation.LibationUtils;
import com.klikli_dev.principiamagica.content.pathing.PathingShapes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Shared behaviour of the vessels: the Wabet Basin, Steeping Jar, Alembic, Natron Bed, Storage Jar and Dregs Jar. They hold a libation,
 * run their operation (if any) and drain it through an open spout. The spout is a separate vessel tap block placed beside the vessel.
 */
public abstract class VesselBlock extends BaseEntityBlock {
    /**
     * A vessel taller than a step is solid for mobs, so it is not open ground. Shorter states keep vanilla's answer.
     */
    @Override
    protected boolean isPathfindable(BlockState state, PathComputationType type) {
        return !PathingShapes.isTallerThanStep(state) && super.isPathfindable(state, type);
    }


    protected VesselBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    /**
     * @return the block entity type of this vessel.
     */
    protected abstract BlockEntityType<? extends VesselBlockEntity> blockEntityType();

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
        return vesselTicker(level, type, this.blockEntityType());
    }

    private static <T extends BlockEntity, E extends VesselBlockEntity> BlockEntityTicker<T> vesselTicker(
            Level level, BlockEntityType<T> type, BlockEntityType<E> expected) {
        return LibationUtils.ticker(level, type, expected, VesselBlockEntity::tick, LibationClientEffects.get()::tickVessel);
    }

    /**
     * A held item goes to the vessel's item use: a spout or tap is placed, anything else is used by its own item use.
     */
    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hitResult) {
        return LibationUtils.useItemOn(level, pos, stack, player, hand);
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
