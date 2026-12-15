// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.magicparticleslib.premade.particle.glow.GlowParticleOptions;
import com.klikli_dev.principiamagica.content.libation.LibationClientEffects;
import com.klikli_dev.principiamagica.content.libation.LiquidArea;
import com.klikli_dev.principiamagica.content.libation.PrincipleDripOptions;
import com.klikli_dev.principiamagica.content.libation.PrincipleSplashOptions;
import com.klikli_dev.principiamagica.content.libation.channel.ChannelBlockEntity;
import com.klikli_dev.principiamagica.content.libation.seep.SeepJarBlockEntity;
import com.klikli_dev.principiamagica.content.libation.seep.SeepStreamPath;
import com.klikli_dev.principiamagica.content.libation.drying.DryingSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.lift.FireLiftBlockEntity;
import com.klikli_dev.principiamagica.content.libation.sema.SemaTableBlockEntity;
import com.klikli_dev.principiamagica.content.libation.slab.LibationSlabBlockEntity;
import com.klikli_dev.principiamagica.content.libation.spout.LibationSpoutBlock;
import com.klikli_dev.principiamagica.content.libation.spout.LibationSpoutHost;
import com.klikli_dev.principiamagica.content.libation.spout.SpoutBlockEntity;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;


/**
 * Client-only particles of the libation slab, drying slab, imbuing trough and spouts. Driven by the synced block entity state.
 */
public final class LibationEffects implements LibationClientEffects.Handler {

    private static final float FIZZ_CHANCE = 0.5F;
    private static final float DISSOLVING_SOUND_CHANCE = 0.08F;
    private static final float FIZZ_SIZE = 0.05F;
    private static final int FIZZ_AGE = 14;
    private static final float MOTE_CHANCE = 0.2F;
    private static final float MOTE_SIZE = 0.04F;
    private static final int MOTE_AGE = 24;
    /**
     * The motes spawn within this many pixels of the edge of the trough, over the spread.
     */
    private static final float MOTE_EDGE = 3.0F;
    private static final float MOTE_SPREAD = 10.0F;
    private static final double MOTE_DRIFT = 0.004;
    private static final double MOTE_RISE = 0.02;
    private static final float STEAM_CHANCE = 0.06F;
    /**
     * The chance per client tick that a drying slab plays its shimmer: about one every 4 seconds at 20 ticks per second.
     */
    private static final float SHIMMER_CHANCE = 1.0F / 80.0F;
    private static final float FIREBOX_CRACKLE_CHANCE = 0.05F;
    private static final float FIREBOX_SMOKE_CHANCE = 0.3F;
    /**
     * Ticks a droplet of a seep stream takes from the jar mouth to its receiver along the arc.
     */
    private static final int STREAM_TRAVEL_TICKS = 24;
    private static final float STREAM_SPLASH_CHANCE = 0.06F;

    @Override
    public void tickSlab(Level level, BlockPos pos, BlockState state, LibationSlabBlockEntity slab) {
        if (!(level instanceof ClientLevel clientLevel)) {
            return;
        }

        RandomSource random = level.getRandom();
        if (slab.isDissolving()) {
            if (random.nextFloat() < FIZZ_CHANCE) {
                spawnFizz(clientLevel, pos, slab.getDissolveColor());
            }
            if (random.nextFloat() < DISSOLVING_SOUND_CHANCE) {
                clientLevel.playLocalSound(pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5,
                        SoundRegistry.LIBATION_SLAB_DISSOLVING.get(), SoundSource.BLOCKS, 1.0F, 1.0F, false);
            }
        }
    }

    /**
     * Droplets travel the arcs of the seep jar's streams, one per stream every other tick, each phase-shifted so the
     * streams do not pulse in step. A droplet is a vanilla water drip spawned on the arc: it hangs a moment and
     * falls, which along the moving spawn point reads as water running down the stream. Now and then a splash
     * springs where the stream enters its receiver.
     */
    @Override
    public void tickSeepJar(Level level, BlockPos pos, BlockState state, SeepJarBlockEntity jar) {
        if (!(level instanceof ClientLevel clientLevel) || jar.streamTargets().isEmpty() || jar.streamFlow() <= 0) {
            return;
        }
        long time = level.getGameTime();
        for (BlockPos target : jar.streamTargets()) {
            double phaseTicks = SeepStreamPath.phase(pos, target) / (Math.PI * 2.0) * STREAM_TRAVEL_TICKS;
            if ((time + (long) phaseTicks) % 2 == 0) {
                double t = ((time + phaseTicks) % STREAM_TRAVEL_TICKS) / STREAM_TRAVEL_TICKS;
                Vec3 point = SeepStreamPath.point(pos, target, t, time);
                clientLevel.addParticle(ParticleTypes.DRIPPING_WATER, point.x, point.y, point.z, 0.0, 0.0, 0.0);
            }
            if (level.getRandom().nextFloat() < STREAM_SPLASH_CHANCE) {
                Vec3 entry = SeepStreamPath.entry(target);
                clientLevel.addParticle(ParticleTypes.SPLASH, entry.x, entry.y, entry.z,
                        (level.getRandom().nextDouble() - 0.5) * 0.08, 0.06, (level.getRandom().nextDouble() - 0.5) * 0.08);
            }
        }
    }

    /**
     * Drips from an open spout or the tap of a vessel. Each drip hangs from the nozzle and falls straight down into the cell below.
     */
    @Override
    public void tickSpout(Level level, BlockPos pos, BlockState state, SpoutBlockEntity spout) {
        if (!(level instanceof ClientLevel clientLevel) || !spout.getDrips().tick()) {
            return;
        }

        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        LibationGeometry.Point drip = state.getBlock() instanceof LibationSpoutBlock ? LibationGeometry.SPOUT_DRIP : LibationGeometry.VESSEL_DRIP;
        spawnDrip(clientLevel, pos, facing, drip, hostChain(level, pos, facing), pos.below());
    }

    @Override
    public void tickVessel(Level level, BlockPos pos, BlockState state, VesselBlockEntity vessel) {
        VesselEffects.tick(level, pos, state, vessel);
        if (vessel instanceof SemaTableBlockEntity table) {
            SemaTableEffects.tick(level, pos, table);
        }
    }

    /**
     * Drips from an exit of a libation channel. The drip falls straight down onto the surface of the receiver below.
     */
    @Override
    public void tickChannel(Level level, BlockPos pos, BlockState state, ChannelBlockEntity channel) {
        if (!(level instanceof ClientLevel clientLevel) || !channel.getDrips().tick()) {
            return;
        }
        spawnDrip(clientLevel, pos, Direction.NORTH, LibationGeometry.CHANNEL_DRIP, channel.getDrainChain(), pos.below());
    }

    /**
     * The lit firebox crackles and smokes at its opening, like a furnace. The drips fall from the side outlets of the column, one after
     * another, see {@link FireLiftBlockEntity#nextDripOutlet}.
     */
    @Override
    public void tickFireLift(Level level, BlockPos pos, BlockState state, FireLiftBlockEntity lift) {
        if (!(level instanceof ClientLevel clientLevel)) {
            return;
        }
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (state.getValue(BlockStateProperties.LIT)) {
            RandomSource random = level.getRandom();
            Vec3 opening = LibationGeometry.toWorld(pos, facing, LibationGeometry.LIFT_FIREBOX.x(), LibationGeometry.LIFT_FIREBOX.y(), LibationGeometry.LIFT_FIREBOX.z());
            if (random.nextFloat() < FIREBOX_CRACKLE_CHANCE) {
                clientLevel.playLocalSound(opening.x, opening.y, opening.z, SoundEvents.CAMPFIRE_CRACKLE, SoundSource.BLOCKS, 0.6F, 1.0F, false);
            }
            if (random.nextFloat() < FIREBOX_SMOKE_CHANCE) {
                clientLevel.addParticle(ParticleTypes.SMOKE, opening.x, opening.y, opening.z, 0.0, 0.03, 0.0);
            }
        }
        if (!lift.getDrips().tick()) {
            return;
        }
        FireLiftBlockEntity.Outlet outlet = lift.nextDripOutlet(level, pos);
        if (outlet != null && outlet.side() != null) {
            spawnDrip(clientLevel, outlet.source(), outlet.side(), LibationGeometry.LIFT_OUTLET_DRIP, lift.getDrainChain(), outlet.target());
        }
    }

    /**
     * While the slab dries its item in the light, steam rises from the item now and then, and a soft shimmer comes every few seconds. The
     * shimmer waits while the slab is blocked, so it sounds only while the item is really drying.
     */
    @Override
    public void tickDrying(Level level, BlockPos pos, BlockState state, DryingSlabBlockEntity drying) {
        if (!(level instanceof ClientLevel clientLevel) || level.getMaxLocalRawBrightness(pos.above()) <= 0) {
            return;
        }

        RandomSource random = level.getRandom();
        ItemStack input = drying.getInput();
        if (input.isEmpty() || LibationRecipes.drying(input).isEmpty()) {
            return;
        }
        if (drying.blockedReason() == null && random.nextFloat() < SHIMMER_CHANCE) {
            clientLevel.playLocalSound(pos, SoundRegistry.DRYING_SLAB_SHIMMER.get(), SoundSource.BLOCKS, 1.0F, 0.9F + 0.2F * random.nextFloat(), false);
        }
        if (random.nextFloat() >= STEAM_CHANCE) {
            return;
        }
        Vec3 at = LibationGeometry.toWorld(pos, Direction.NORTH, LibationGeometry.DRYING_ITEM_CENTER, LibationGeometry.DRYING_SURFACE_Y + 1.0F, LibationGeometry.DRYING_ITEM_CENTER);
        clientLevel.addParticle(ParticleTypes.WHITE_SMOKE, at.x, at.y, at.z, 0.0, 0.02, 0.0);
    }

    /**
     * Drops a principle drip from a spout, tap or channel tip. The drip hangs, then falls straight down onto the surface of the target it flows into.
     * The drip takes the animated colour of the chain at the time it drops, so a steady flow cycles through the colours of the chain.
     *
     * @param chain  the chain that flows, its animated colour is sampled now.
     * @param target the block the drip flows into, below the spout for taps and one forward and down for a channel.
     */
    static void spawnDrip(ClientLevel level, BlockPos pos, Direction facing, LibationGeometry.Point drip, Chain chain, BlockPos target) {
        Vec3 origin = LibationGeometry.toWorld(pos, facing, drip.x(), drip.y(), drip.z());
        float landY = pos.getY() + recipientSurfaceY(level, pos, target);
        int color = ChainColors.colorAt(chain, ChainColors.currentTime());
        level.addParticle(new PrincipleDripOptions(color, landY), origin.x, origin.y, origin.z, 0.0, 0.0, 0.0);
    }

    /**
     * Height of the surface of the target that receives the drain at spout, relative to that spout. Uses the liquid level of a
     * trough, basin or jar, or the top of the target block.
     */
    static float recipientSurfaceY(Level level, BlockPos spout, BlockPos target) {
        float base = target.getY() - spout.getY();
        BlockEntity blockEntity = level.getBlockEntity(target);
        LiquidArea liquid = liquidOf(blockEntity);
        if (liquid != null && blockEntity instanceof LibationContainer container) {
            return base + liquid.surfaceY(container.getLibation().volume());
        }
        return base + 1.0F;
    }

    /**
     * @return the chain drained last by the host of a spout: the run-off of a slab, or the drain of a vessel. {@link Chain#EMPTY} if there is none.
     */
    static Chain hostChain(@Nullable Level level, BlockPos spout, Direction facing) {
        BlockEntity host = level == null ? null : level.getBlockEntity(spout.relative(facing.getOpposite()));
        if (host instanceof LibationSpoutHost spoutHost) {
            return spoutHost.getDrainChain();
        }
        if (host instanceof VesselBlockEntity vessel) {
            return vessel.getDrainChain();
        }
        return Chain.EMPTY;
    }

    private static LiquidArea liquidOf(BlockEntity blockEntity) {
        if (blockEntity instanceof VesselBlockEntity vessel) {
            return vessel.properties().liquid();
        }
        if (blockEntity instanceof ChannelBlockEntity) {
            return ChannelBlockEntity.LIQUID_CORE;
        }
        if (blockEntity instanceof ImbuingTroughBlockEntity) {
            return LibationGeometry.TROUGH;
        }
        return null;
    }

    /**
     * While the trough works on its item, motes of its libation rise from the surface near the item and drift towards its centre, where
     * the item lies. A mote comes every few ticks, so the trough reads as busy without being noisy.
     */
    @Override
    public void tickTrough(Level level, BlockPos pos, BlockState state, ImbuingTroughBlockEntity trough) {
        if (!(level instanceof ClientLevel clientLevel) || !trough.isProcessing()) {
            return;
        }
        ImbuingTroughSound.ensurePlaying(clientLevel, pos);
        if (level.getRandom().nextFloat() < MOTE_CHANCE) {
            spawnMote(clientLevel, pos, ChainColors.colorAt(trough.getLibation().chain(), ChainColors.currentTime()), trough.getLibation().volume());
        }
    }

    private static void spawnMote(ClientLevel level, BlockPos pos, int color, int volume) {
        RandomSource random = level.getRandom();
        float x = MOTE_EDGE + random.nextFloat() * (MOTE_SPREAD);
        float z = MOTE_EDGE + random.nextFloat() * (MOTE_SPREAD);
        float y = LibationGeometry.TROUGH.surfaceLevel(volume);
        Vec3 at = LibationGeometry.toWorld(pos, Direction.NORTH, x, y, z);
        // The drift points at the centre of the trough, pixels to blocks per tick
        double dx = (LibationGeometry.SLAB_ITEM_CENTER - x) * MOTE_DRIFT;
        double dz = (LibationGeometry.SLAB_ITEM_CENTER - z) * MOTE_DRIFT;
        level.addParticle(GlowParticleOptions.of(0xFF000000 | color).size(MOTE_SIZE).age(MOTE_AGE), at.x, at.y, at.z, dx, MOTE_RISE, dz);
    }

    private static void spawnFizz(ClientLevel level, BlockPos pos, int color) {
        float center = LibationGeometry.SLAB_ITEM_CENTER;
        Vec3 at = LibationGeometry.toWorld(pos, Direction.NORTH, center, LibationGeometry.SLAB_SURFACE_Y + 0.5F, center);
        level.addParticle(GlowParticleOptions.of(0xFF000000 | color).size(FIZZ_SIZE).age(FIZZ_AGE), at.x, at.y, at.z, 0.0, 0.02, 0.0);
    }

    /**
     * Linear blend of two RGB colours.
     *
     * @param t 0 returns {@code from}, 1 returns {@code to}.
     */
    static int mix(int from, int to, float t) {
        return channel(from, to, t, 16) << 16 | channel(from, to, t, 8) << 8 | channel(from, to, t, 0);
    }

    private static int channel(int from, int to, float t, int shift) {
        return (int) Mth.lerp(t, (from >> shift) & 0xFF, (to >> shift) & 0xFF);
    }
}
