// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

import java.util.HashMap;
import java.util.Map;

/**
 * The working loop of an Imbuing Trough. It plays while the trough imbues its item, and stops when the trough stops. The volume fades in,
 * and the pitch swings around the base pitch, so the loop does not sit still. The swing is computed here rather than recorded, see the
 * sound definitions. Only one loop plays per trough.
 * <p>
 * Client-only. Started from {@link LibationEffects#tickTrough}, which runs on every client tick of a trough.
 */
public final class ImbuingTroughSound extends AbstractTickableSoundInstance {

    private static final Map<BlockPos, ImbuingTroughSound> ACTIVE = new HashMap<>();
    private static final float VOLUME = 1.0F;
    private static final int FADE_IN_TICKS = 20;
    private static final float PITCH_SWING = 0.06F;
    private static final float PITCH_PERIOD_TICKS = 24.0F;

    private final ClientLevel level;
    private final BlockPos pos;
    private int age;

    private ImbuingTroughSound(ClientLevel level, BlockPos pos) {
        super(SoundRegistry.IMBUING_TROUGH_WORK.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
        this.level = level;
        this.pos = pos;
        this.looping = true;
        this.delay = 0;
        this.relative = false;
        this.volume = 0.0F;
        this.x = pos.getX() + 0.5D;
        this.y = pos.getY() + 0.5D;
        this.z = pos.getZ() + 0.5D;
    }

    /**
     * Starts the loop of the trough at the position, unless a loop of that trough in this level already plays.
     * <p>
     * A tracked instance only counts as playing if the sound manager still has it. An instance that the engine refused to start
     * is replaced, so a refused start does not block later attempts.
     */
    public static void ensurePlaying(ClientLevel level, BlockPos pos) {
        SoundManager soundManager = Minecraft.getInstance().getSoundManager();
        ImbuingTroughSound active = ACTIVE.get(pos);
        if (active != null && active.level == level && !active.isStopped() && soundManager.isActive(active)) {
            return;
        }
        if (active != null) {
            active.stop();
        }
        ImbuingTroughSound sound = new ImbuingTroughSound(level, pos);
        ACTIVE.put(pos, sound);
        soundManager.play(sound);
    }

    /**
     * The loop starts at volume zero to fade in. Vanilla drops zero-volume sounds unless they can start silently.
     */
    @Override
    public boolean canStartSilent() {
        return true;
    }

    @Override
    public void tick() {
        if (!(this.level.getBlockEntity(this.pos) instanceof ImbuingTroughBlockEntity trough) || !trough.isProcessing()) {
            this.stop();
            ACTIVE.remove(this.pos, this);
            return;
        }

        this.age++;
        this.volume = VOLUME * Mth.clamp(this.age / (float) FADE_IN_TICKS, 0.0F, 1.0F);
        this.pitch = 1.0F + PITCH_SWING * Mth.sin(this.age * Mth.TWO_PI / PITCH_PERIOD_TICKS);
    }
}
