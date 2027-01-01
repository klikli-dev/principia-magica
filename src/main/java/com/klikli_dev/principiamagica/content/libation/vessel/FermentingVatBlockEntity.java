// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.libation.PrincipleSplashOptions;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * The Fermenting Vat flips the first link of a chain into its opposite without offerings. While fermenting and for
 * {@link #ISFET_DURATION} ticks after a pass completes, it emits Isfet that raises the agitation of nearby Meridian Daises.
 */
public class FermentingVatBlockEntity extends VesselBlockEntity {

    public static final int ISFET_DURATION = 600;
    private static final String ISFET_TICKS_KEY = "isfet_ticks";

    private int isfetTicks;

    public FermentingVatBlockEntity(BlockEntityType<? extends VesselBlockEntity> type, BlockPos pos, BlockState state,
                                    VesselProperties properties) {
        super(type, pos, state, properties);
    }

    public int isfetTicks() {
        return this.isfetTicks;
    }

    public boolean isEmittingIsfet() {
        return this.isPassActive() || this.isfetTicks > 0;
    }

    @Override
    protected void serverTick(Level level, BlockPos pos, BlockState state) {
        super.serverTick(level, pos, state);
        if (this.isfetTicks > 0) {
            this.isfetTicks--;
            if (this.isfetTicks == 0) {
                this.sync.syncNow();
            }
        }
        if (this.isPassActive() && level instanceof ServerLevel serverLevel && level.getGameTime() % 12L == 0L) {
            serverLevel.sendParticles(ParticleTypes.SMOKE,
                    pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                    1, 0.18, 0.08, 0.18, 0.01);
        }
    }

    @Override
    protected void onPassCompleted(Libation result) {
        this.isfetTicks = ISFET_DURATION;
        if (this.level instanceof ServerLevel serverLevel) {
            serverLevel.playSound(null, this.worldPosition, SoundEvents.BREWING_STAND_BREW, SoundSource.BLOCKS, 0.8F, 0.75F);
            serverLevel.sendParticles(ParticleTypes.SMOKE,
                    this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 0.9, this.worldPosition.getZ() + 0.5,
                    10, 0.25, 0.15, 0.25, 0.02);
            serverLevel.sendParticles(new PrincipleSplashOptions(result.chain().representativeColor()),
                    this.worldPosition.getX() + 0.5, this.worldPosition.getY() + 0.85, this.worldPosition.getZ() + 0.5,
                    6, 0.22, 0.12, 0.22, 0.04);
        }
        this.sync.syncNow();
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.isfetTicks = input.getIntOr(ISFET_TICKS_KEY, 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        if (this.isfetTicks > 0) {
            output.putInt(ISFET_TICKS_KEY, this.isfetTicks);
        }
    }
}
