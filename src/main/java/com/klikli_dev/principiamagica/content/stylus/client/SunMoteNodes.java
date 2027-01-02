// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.magicparticleslib.premade.particle.auranode.AuraNodeParticleOptions;
import com.klikli_dev.principiamagica.content.stylus.world.SunMoteClientHooks;
import com.klikli_dev.principiamagica.registry.AuraNodePresetRegistry;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Keeps exactly one Magic Particles Lib aura node particle alive for every loaded Sun-Mote block.
 * <p>
 * The block's block entity reports when it enters or leaves the client level (placement, chunk load, relog, break,
 * chunk unload), and a light client tick sweep reconciles the live nodes with the block states as a safety net. The
 * aura node particles are created directly through the particle engine with an unbounded lifetime, bypassing the
 * particle status setting, so they render even with particles set to Minimal. Nothing here uses timers or respawns:
 * a node is created once per block and removed the moment its block, chunk or level goes away.
 */
public final class SunMoteNodes implements SunMoteClientHooks.Listener {

    public static final SunMoteNodes INSTANCE = new SunMoteNodes();

    /**
     * About the scale of the old cube orb: the core orb is roughly a third of a block across and the strands reach a
     * bit further.
     */
    private static final float NODE_SCALE = 0.60F;

    private static final Set<BlockPos> WANTED = new HashSet<>();
    private static final Map<BlockPos, Particle> NODES = new HashMap<>();
    private static ClientLevel trackedLevel;

    private SunMoteNodes() {
    }

    @Override
    public void onMoteAdded(Level level, BlockPos pos) {
        if (!(level instanceof ClientLevel client)) {
            return;
        }
        if (trackedLevel != client) {
            // Level changed: the particle engine already cleared the old level's particles.
            clearState();
            trackedLevel = client;
        }
        WANTED.add(pos.immutable());
    }

    @Override
    public void onMoteRemoved(Level level, BlockPos pos) {
        if (trackedLevel != level) {
            return;
        }
        WANTED.remove(pos);
        Particle particle = NODES.remove(pos);
        if (particle != null) {
            particle.remove();
        }
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            clearState();
            return;
        }
        if (level != trackedLevel) {
            clearState();
            trackedLevel = level;
        }
        if (WANTED.isEmpty() && NODES.isEmpty()) {
            return;
        }

        // Kill particles whose block vanished without a block entity hook (or whose chunk unloaded) and drop dead ones.
        Iterator<Map.Entry<BlockPos, Particle>> nodeIt = NODES.entrySet().iterator();
        while (nodeIt.hasNext()) {
            Map.Entry<BlockPos, Particle> entry = nodeIt.next();
            BlockPos pos = entry.getKey();
            if (!isPresent(level, pos)) {
                entry.getValue().remove();
                nodeIt.remove();
                WANTED.remove(pos);
            } else if (!entry.getValue().isAlive()) {
                nodeIt.remove();
            }
        }

        Iterator<BlockPos> wantedIt = WANTED.iterator();
        while (wantedIt.hasNext()) {
            BlockPos pos = wantedIt.next();
            if (!isPresent(level, pos)) {
                wantedIt.remove();
                Particle stale = NODES.remove(pos);
                if (stale != null) {
                    stale.remove();
                }
                continue;
            }
            if (NODES.containsKey(pos)) {
                continue;
            }
            // Direct particle engine creation ignores the client particle status, so motes show even on Minimal.
            // The effectively unlimited lifetime means the node never expires or needs a respawn timer.
            AuraNodeParticleOptions options = new AuraNodeParticleOptions(
                    AuraNodePresetRegistry.SUN_MOTE_ID, 0xFFFFFFFF, NODE_SCALE, Integer.MAX_VALUE);
            Particle particle = minecraft.particleEngine.createParticle(options,
                    pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 0.0, 0.0, 0.0);
            if (particle != null) {
                NODES.put(pos.immutable(), particle);
            }
        }
    }

    private static boolean isPresent(ClientLevel level, BlockPos pos) {
        return level.isLoaded(pos) && level.getBlockState(pos).is(BlockRegistry.SUN_MOTE.get());
    }

    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        reset();
    }

    public static void onClone(ClientPlayerNetworkEvent.Clone event) {
        reset();
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide() && event.getLevel() == trackedLevel) {
            reset();
        }
    }

    private static void reset() {
        // The particle engine clears its own particles on level change/logout; only forget our bookkeeping.
        clearState();
    }

    private static void clearState() {
        WANTED.clear();
        NODES.clear();
        trackedLevel = null;
    }
}
