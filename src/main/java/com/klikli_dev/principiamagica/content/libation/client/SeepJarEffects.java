// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.magicparticleslib.premade.particle.essentiastream.EssentiaStreamParticleOptions;
import com.klikli_dev.magicparticleslib.premade.particle.essentiastream.EssentiaStreams;
import com.klikli_dev.principiamagica.content.libation.seep.SeepJarBlockEntity;
import com.klikli_dev.principiamagica.content.libation.seep.SeepStreamPath;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Client-only streams of the seep jar: while receivers took its water in the last cycle, each of them is fed by an
 * essentia stream of blue water, like the streams of the Sema Table, see {@link SemaTableEffects} and the shared
 * settings in {@link StreamEffects}. The route of a stream is {@link SeepStreamPath#route}: up out of the jar's
 * mouth, over in a rounded corner and down into the receiver.
 * <p>
 * The streams are spawned every {@link StreamEffects#EMIT_INTERVAL} ticks with a stable key per jar and receiver
 * (see {@link #streamKey}). Emits with the same key extend the live stream, so one stream per receiver runs across
 * cycles and short pauses. The tail is anchored at the jar while the receiver keeps taking water, so the stream
 * stays connected from mouth to receiver. Once a receiver stops taking water, nothing is spawned to it any more, and
 * the tail travels along the stream, so it drains away in about the time the stream takes to fly.
 * <p>
 * Each stream's body is sized by the water it carries to its receiver in a cycle: a thin stream for a small share,
 * the Sema Table's own radius for a full one, see {@link SeepStreamPath#streamRadius(int)}.
 */
public final class SeepJarEffects {

    private SeepJarEffects() {
    }

    /**
     * Spawns the streams to the receivers that took water in the last cycle. Only every
     * {@link StreamEffects#EMIT_INTERVAL} game ticks, so the streams merge and keep flowing.
     */
    public static void tick(Level level, BlockPos pos, SeepJarBlockEntity jar) {
        if (!(level instanceof ClientLevel clientLevel) || jar.streamTargets().isEmpty()
                || level.getGameTime() % StreamEffects.EMIT_INTERVAL != 0) {
            return;
        }
        for (BlockPos target : jar.streamTargets()) {
            int flow = jar.streamFlowTo(target);
            if (flow > 0) {
                emit(clientLevel, pos, target, flow);
            }
        }
    }

    /**
     * Spawns the stream of seeped water from the jar to one receiver, in vanilla water blue like the streams of the
     * Sema Table are coloured by their chains, its body sized by the flow it carries there.
     *
     * @param level  the client level.
     * @param jarPos the position of the seep jar.
     * @param target the position of the receiver taking its water.
     * @param flow   the water sent to the receiver in a cycle, in mB.
     */
    private static void emit(ClientLevel level, BlockPos jarPos, BlockPos target, int flow) {
        SeepStreamPath.Route route = SeepStreamPath.route(jarPos, target);
        EssentiaStreamParticleOptions.Builder builder = StreamEffects.builder(
                LiquidRenderer.WATER_COLOR, streamKey(jarPos, target), route.start(), route.launchDirection(),
                SeepStreamPath.streamRadius(flow));
        for (Vec3 via : route.waypoints()) {
            builder.via(via);
        }
        EssentiaStreams.spawn(level, builder.to(route.end()).build());
    }

    /**
     * The key of a receiver's stream: one per jar and receiver. Emits with the same key extend the live stream,
     * across cycles and short pauses, and a moved receiver gets a new key and route. The key holds the jar position,
     * because the route starts there.
     *
     * @return the key, in the form {@code principiamagica:seep/<jar>/<receiver>}, with the positions as packed longs.
     */
    private static String streamKey(BlockPos jarPos, BlockPos target) {
        return "principiamagica:seep/" + jarPos.asLong() + "/" + target.asLong();
    }
}
