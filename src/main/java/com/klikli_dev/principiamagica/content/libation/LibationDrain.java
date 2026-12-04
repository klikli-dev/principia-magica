// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import java.util.function.Predicate;

/**
 * Drains the libation of a {@link LibationTank} into the block at a target position, one portion at a time at the rate of
 * {@link LibationFlow}. Waits while there is no target, or the target does not accept the portion.
 * <p>
 * A vessel drains through an open spout ({@link #tick}), the libation channel drains to the block one forward and down ({@link #tickTo}).
 * Owns the cooldown and the colour of the last portion, so a block entity holds a drain and ticks it. Starting and stopping the
 * drain sync the host at once, portions are requested.
 */
public final class LibationDrain {

    private static final String CHAIN_KEY = "drain_chain";

    private final LibationTank tank;
    private final SyncThrottle sync;
    private int cooldown;
    /**
     * True from the portion that starts the drain until the drain stops, so the stop is synced once.
     */
    private boolean draining;
    private boolean playDripSound;
    private Chain chain = Chain.EMPTY;

    /**
     * @param tank the tank that is drained.
     * @param sync the throttle of the host of the tank.
     */
    public LibationDrain(LibationTank tank, SyncThrottle sync) {
        this.tank = tank;
        this.sync = sync;
    }

    /**
     * The vessel may already be empty while the last drained portion is still falling, so drain visuals use the chain that was
     * drained rather than the current contents. Clients colour their drips with the animated colour of this chain, see {@code ChainColors}.
     *
     * @return the chain drained last. {@link Chain#EMPTY} before the first portion.
     */
    public Chain chain() {
        return this.chain;
    }

    /**
     * Ticks the drain of a host through its open spout, which drains into the block below it.
     */
    public void tick(BlockEntity host) {
        this.tick(host, spout -> true);
    }

    /**
     * Ticks the drain of a host through its open spout, if the spout is allowed to drain it: the spout is the drip source, the block below
     * it the target. A spout that is not allowed holds the libation back, and the drain stops.
     *
     * @param allowed decides from the state of the spout whether it drains now.
     */
    public void tick(BlockEntity host, Predicate<BlockState> allowed) {
        Level level = host.getLevel();
        if (level == null) {
            return;
        }
        BlockPos spout = LibationUtils.openSpout(level, host.getBlockPos());
        if (spout == null || !allowed.test(level.getBlockState(spout))) {
            this.stop();
            return;
        }
        this.tickTo(host, spout, spout.below());
    }

    /**
     * Ticks the drain of the host, which owns the tank. Moves one portion per interval into the target, if the target takes it. Sends the
     * drip event to the clients at the source when a portion moved, and syncs the host: at once when the drain starts or stops, otherwise
     * with the portion as a request.
     *
     * @param host   the block entity that owns the tank.
     * @param source the block that drips, it receives the drip event.
     * @param target the block the libation flows into. Never the host itself.
     */
    public void tickTo(BlockEntity host, BlockPos source, BlockPos target) {
        Level level = host.getLevel();
        // A target that is the host itself is refused: the libation would only go round in circles
        if (level == null || this.tank.isEmpty() || target.equals(host.getBlockPos())) {
            this.stop();
            return;
        }
        if (++this.cooldown < LibationFlow.DRAIN_INTERVAL) {
            return;
        }
        this.cooldown = 0;

        Libation before = this.tank.libation();
        int moved = moveInto(level, this.tank, target);
        if (moved <= 0) {
            this.stop();
            return;
        }
        this.chain = before.chain();
        boolean starting = !this.draining;
        this.draining = !this.tank.isEmpty();
        if (starting || !this.draining) {
            this.sync.syncNow();
        } else {
            this.sync.requestSync();
        }
        level.blockEvent(source, level.getBlockState(source).getBlock(), LibationFlow.EVENT_DRIP, moved);
        this.playDripSound = !this.playDripSound;
        if (this.playDripSound) {
            level.playSound(null, target, SoundRegistry.SPOUT_DRIP.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        }
    }

    /**
     * @return true if the block at pos takes libation from the given face: a libation container, or a fluid capability on that face.
     */
    public static boolean canReceive(Level level, BlockPos pos, Direction face) {
        return level.getBlockEntity(pos) instanceof LibationContainer || level.getCapability(Capabilities.Fluid.BLOCK, pos, face) != null;
    }

    /**
     * Moves one portion out of the tank into the block at the target, from the bottom face of the target. See {@link #moveInto(Level,
     * LibationTank, BlockPos, Direction)}.
     */
    public static int moveInto(Level level, LibationTank tank, BlockPos target) {
        return moveInto(level, tank, target, Direction.UP);
    }

    /**
     * Moves one portion out of the tank into the block at the target, see {@link LibationFlow#DRAIN_AMOUNT}. Shared by the drains, the
     * libation channel and the fire lift.
     * <p>
     * A block of ours that holds libation receives the Ka directly ({@link LibationTank#move}), a full portion keeps the sub-mB
     * remainder. Any other block receives mB through its fluid capability, see {@link LibationTank} for that rule.
     *
     * @param level  the level of the target.
     * @param tank   the tank that gives the portion.
     * @param target the block the portion flows into.
     * @param face   the face of the target the portion enters through, for the fluid capability.
     * @return the volume in mB that moved.
     */
    public static int moveInto(Level level, LibationTank tank, BlockPos target, Direction face) {
        if (level.getBlockEntity(target) instanceof LibationContainer container) {
            return LibationTank.move(tank, container.libationTank(), LibationFlow.DRAIN_AMOUNT).volume();
        }
        ResourceHandler<FluidResource> handler = level.getCapability(Capabilities.Fluid.BLOCK, target, face);
        if (handler == null) {
            return 0;
        }
        return ResourceHandlerUtil.move(tank, handler, FluidRegistry::isLibation, LibationFlow.DRAIN_AMOUNT, null);
    }

    /**
     * Resets the cooldown. Syncs at once if the drain was running, so the clients stop with the drain.
     */
    public void stop() {
        this.cooldown = 0;
        this.playDripSound = false;
        if (this.draining) {
            this.draining = false;
            this.sync.syncNow();
        }
    }

    public void load(ValueInput input) {
        this.chain = input.read(CHAIN_KEY, Chain.CODEC).orElse(Chain.EMPTY);
    }

    public void save(ValueOutput output) {
        output.store(CHAIN_KEY, Chain.CODEC, this.chain);
    }
}
