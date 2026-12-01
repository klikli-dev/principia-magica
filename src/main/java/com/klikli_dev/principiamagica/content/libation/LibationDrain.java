// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import java.util.function.BooleanSupplier;

/**
 * Drains the libation of a {@link LibationTank} through an open spout into the drain target below the spout, at the rate of
 * {@link LibationFlow}. Waits while the spout is closed, there is no target, or the target does not accept the portion.
 * <p>
 * Owns the cooldown and the colour of the last portion, so a block entity holds a drain and ticks it, and only the drain-capable
 * block entities pay for it. Starting and stopping the drain sync the host at once, portions are requested.
 */
public final class LibationDrain {

    private static final String COLOR_KEY = "drain_color";
    private static final String BYPRODUCT_COLOR_KEY = "byproduct_drain_color";

    private final LibationTank tank;
    private final SyncThrottle sync;
    /**
     * Whether this drain takes the byproduct of its host, through a byproduct tap, instead of the main libation.
     */
    private final boolean byproduct;
    /**
     * The key the colour is saved under, separate for the main and the byproduct drain so both survive a save.
     */
    private final String colorKey;
    /**
     * Whether the drain may run right now, e.g. a Natron Bed releases its byproduct only once its main tank is empty.
     */
    private final BooleanSupplier open;
    private int cooldown;
    /**
     * True from the portion that starts the drain until the drain stops, so the stop is synced once.
     */
    private boolean draining;
    private boolean playDripSound;
    private int color = Chain.EMPTY.color();

    /**
     * A drain of the main libation through any open spout.
     *
     * @param tank the tank that is drained.
     * @param sync the throttle of the host of the tank.
     */
    public LibationDrain(LibationTank tank, SyncThrottle sync) {
        this(tank, sync, false, () -> true);
    }

    /**
     * @param tank      the tank that is drained.
     * @param sync      the throttle of the host of the tank.
     * @param byproduct true to drain through byproduct taps only, false for the main spouts.
     * @param open      whether the drain may run right now.
     */
    public LibationDrain(LibationTank tank, SyncThrottle sync, boolean byproduct, BooleanSupplier open) {
        this.tank = tank;
        this.sync = sync;
        this.byproduct = byproduct;
        this.colorKey = byproduct ? BYPRODUCT_COLOR_KEY : COLOR_KEY;
        this.open = open;
    }

    /**
     * The vessel may already be empty while the last drained portion is still falling, so drain visuals use the colour of
     * what was drained rather than the current contents.
     *
     * @return the colour of the chain drained last.
     */
    public int color() {
        return this.color;
    }

    /**
     * Ticks the drain of the host, which owns the tank. Sends the drip event to the clients when a portion moved, and syncs the
     * host: at once when the drain starts or stops, otherwise with the portion as a request.
     */
    public void tick(BlockEntity host) {
        Level level = host.getLevel();
        if (level == null) {
            return;
        }
        BlockPos spout = LibationUtils.openSpout(level, host.getBlockPos(), this.byproduct);
        // A spout that would drain into its own host is refused: the libation would only go round in circles
        if (spout == null || this.tank.isEmpty() || !this.open.getAsBoolean() || spout.below().equals(host.getBlockPos())) {
            this.stop();
            return;
        }
        if (++this.cooldown < LibationFlow.DRAIN_INTERVAL) {
            return;
        }
        this.cooldown = 0;

        Libation before = this.tank.libation();
        int moved = this.drainThrough(level, spout);
        if (moved <= 0) {
            this.stop();
            return;
        }
        this.color = before.chain().color();
        boolean starting = !this.draining;
        this.draining = !this.tank.isEmpty();
        if (starting || !this.draining) {
            this.sync.syncNow();
        } else {
            this.sync.requestSync();
        }
        level.blockEvent(spout, level.getBlockState(spout).getBlock(), LibationFlow.EVENT_DRIP, moved);
        this.playDripSound = !this.playDripSound;
        if (this.playDripSound) {
            level.playSound(null, spout.below(), SoundRegistry.SPOUT_DRIP.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    /**
     * Moves one portion through the spout into the block below it, see {@link LibationFlow#DRAIN_AMOUNT}.
     * <p>
     * A block of ours that holds libation receives the Ka directly ({@link LibationTank#move}), a full portion keeps the sub-mB
     * remainder. Any other block receives mB through its fluid capability, see {@link LibationTank} for that rule.
     *
     * @return the volume in mB that moved.
     */
    private int drainThrough(Level level, BlockPos spout) {
        BlockPos below = spout.below();
        if (level.getBlockEntity(below) instanceof LibationContainer container) {
            return LibationTank.move(this.tank, container.intake(this.tank.libation().chain()), LibationFlow.DRAIN_AMOUNT).volume();
        }
        ResourceHandler<FluidResource> target = LibationUtils.drainTarget(level, spout);
        if (target == null) {
            return 0;
        }
        return ResourceHandlerUtil.move(this.tank, target, FluidRegistry::isLibation, LibationFlow.DRAIN_AMOUNT, null);
    }

    /**
     * Resets the cooldown. Syncs at once if the drain was running, so the clients stop with the drain.
     */
    private void stop() {
        this.cooldown = 0;
        this.playDripSound = false;
        if (this.draining) {
            this.draining = false;
            this.sync.syncNow();
        }
    }

    public void load(ValueInput input) {
        this.color = input.getIntOr(this.colorKey, Chain.EMPTY.color());
    }

    public void save(ValueOutput output) {
        output.putInt(this.colorKey, this.color);
    }
}
