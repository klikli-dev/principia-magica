// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Anchor of a Sun-Mote block. It stores nothing and never ticks: its only job is to announce the exact lifetime of the
 * block to the client, so the client keeps exactly one aura node particle per placed mote from chunk load and relog
 * until the block is removed or its chunk unloads.
 */
public class SunMoteBlockEntity extends BlockEntity {

    public SunMoteBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.SUN_MOTE.get(), pos, state);
    }

    @Override
    public void setLevel(Level level) {
        super.setLevel(level);
        if (level.isClientSide()) {
            SunMoteClientHooks.onMoteAdded(level, this.worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        if (this.level != null && this.level.isClientSide()) {
            SunMoteClientHooks.onMoteRemoved(this.level, this.worldPosition);
        }
        super.setRemoved();
    }
}
