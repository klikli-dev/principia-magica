// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.magicparticleslib.premade.particle.essentiastream.EssentiaStreamParticleOptions;
import net.minecraft.world.phys.Vec3;

/**
 * The shared settings of the essentia streams of the libation blocks, the Sema Table's joins and the seep jar's
 * streams alike: one body radius and head speed, the same steering of the head around its waypoints and corners, and
 * a tail anchored at the source while a stream is fed. A caller starts from {@link #builder}, adds the vias and
 * twirls of its route in travel order and ends with {@code to}, then spawns the result.
 * <p>
 * Streams are spawned every {@link #EMIT_INTERVAL} ticks with a stable key per route. Emits with the same key extend
 * the live stream, so one stream runs across short pauses. Once nothing is spawned, the tail travels along the
 * stream, so it drains away in about the time the stream takes to fly.
 */
public final class StreamEffects {

    /**
     * Ticks between the spawns of a stream. Matches the minimum extension a merged spawn adds to a stream.
     */
    public static final int EMIT_INTERVAL = 5;
    /**
     * The straight-up launch of a stream that rises from its source before it bends towards its target.
     */
    public static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);
    /**
     * Body radius in blocks, as the Everfull Urn stream uses.
     */
    private static final float RADIUS = 0.1F;
    /**
     * Head speed in blocks per second. The Everfull Urn moves its head at 0.05 blocks per tick, which is one block per second.
     */
    private static final float SPEED = 1.0F;
    /**
     * Distance at which the head counts a steered waypoint as reached. Tight, so the turns are sharp rather than cut.
     */
    private static final float WAYPOINT_REACH = 0.1F;
    /**
     * Pull of the head back onto the line of its current leg, so the lift and the drop stay vertical.
     */
    private static final float LEG_STIFFNESS = 0.6F;
    /**
     * Radius of the arc that rounds a corner where the stream bends, where a rise turns over towards its target.
     */
    private static final float CORNER_RADIUS = 0.35F;

    private StreamEffects() {
    }

    /**
     * A stream builder from the source of a route, with the shared settings applied. The caller adds the vias and
     * twirls of the route in travel order and finishes with {@code to}.
     *
     * @param color           the colour of the stream.
     * @param key             the stable key of the route: emits with the same key extend the live stream.
     * @param from            the point the stream leaves its source at.
     * @param launchDirection the direction the stream leaves its source in.
     * @return the builder, ready for the caller to add the route.
     */
    public static EssentiaStreamParticleOptions.Builder builder(int color, String key, Vec3 from, Vec3 launchDirection) {
        return builder(color, key, from, launchDirection, RADIUS);
    }

    /**
     * A stream builder from the source of a route, with the shared settings applied and the given body radius. A
     * caller whose stream carries more or less than the shared stream sizes its body by its flow.
     *
     * @param color           the colour of the stream.
     * @param key             the stable key of the route: emits with the same key extend the live stream.
     * @param from            the point the stream leaves its source at.
     * @param launchDirection the direction the stream leaves its source in.
     * @param radius          the body radius in blocks.
     * @return the builder, ready for the caller to add the route.
     */
    public static EssentiaStreamParticleOptions.Builder builder(int color, String key, Vec3 from, Vec3 launchDirection, float radius) {
        return EssentiaStreamParticleOptions.builder(color)
                .key(key)
                .from(from)
                .launchDirection(launchDirection)
                .radius(radius)
                .speed(SPEED)
                .extend(0)
                .waypointReach(WAYPOINT_REACH)
                .legStiffness(LEG_STIFFNESS)
                .cornerRadius(CORNER_RADIUS)
                .anchorTail(true);
    }
}
