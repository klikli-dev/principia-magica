// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.magicparticleslib.premade.particle.essentiastream.EssentiaStreamParticleOptions;
import com.klikli_dev.magicparticleslib.premade.particle.essentiastream.EssentiaStreams;
import com.klikli_dev.principiamagica.content.libation.sema.SemaTableBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Client-only essentia streams of the Sema Table: while its cycle runs, the Lotus Vase and the Papyrus Vase beside it each send a stream
 * into the table, coloured with their own chain.
 * <p>
 * Each stream rises straight up from the centre of its vase to a peak about one block above the vase top. The corner at the peak is rounded,
 * so the stream bends over the table in a smooth arc. It then spirals down over the table centre in a descending twirl, and it ends on the lid,
 * at the centre of the table top.
 * <p>
 * The streams are spawned every {@link #EMIT_INTERVAL} ticks with a stable key per table, vase and side (see {@link #streamKey}). Emits with
 * the same key extend the live stream, so one stream per vase runs across cycles and short pauses, and a colour change blends into it. The tail
 * is anchored at the vase while the cycle runs, so the stream stays connected from the vase to the lid. Once the cycle stops, nothing is spawned,
 * and the tail travels along the stream, so it drains into the table in about the time the stream takes to fly.
 */
public final class SemaTableEffects {

    /**
     * Ticks between the spawns of a stream. Matches the minimum extension a merged spawn adds to a stream.
     */
    private static final int EMIT_INTERVAL = 5;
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
     * Radius of the arc that rounds the corner at the peak, where the rise turns over the table. The rise is at least 0.75 blocks, so an arc of
     * this radius fits in both legs at the corner.
     */
    private static final float CORNER_RADIUS = 0.35F;

    /**
     * Heights in blocks, relative to the bottom of the table. The vases and the table share one bottom.
     */
    private static final double LOTUS_RIM_Y = 12.0D / 16.0D;
    private static final double PAPYRUS_TOP_Y = 1.0D;
    /**
     * The top of the table, where the stream ends, at the centre.
     */
    private static final double LID_Y = 12.0D / 16.0D;
    /**
     * Height of the centre line at the top of the arc, where the stream crosses over the table and starts the twirl. The visible top is
     * about one block above the Papyrus top, because the body radius adds about {@link #RADIUS} above the centre line.
     */
    private static final double PEAK_Y = 1.9D;
    /**
     * Height the twirl ends at, above the lid. The stream comes down from here onto the lid.
     */
    private static final double TWIRL_END_Y = 1.1D;
    /**
     * Radius of the twirl around the table centre, and its number of turns.
     */
    private static final float TWIRL_RADIUS = 0.25F;
    private static final float TWIRL_TURNS = 1.25F;
    private static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);
    private static final String LOTUS_SIDE = "lotus";
    private static final String PAPYRUS_SIDE = "papyrus";

    private SemaTableEffects() {
    }

    /**
     * Spawns the streams of a running table. Only every {@link #EMIT_INTERVAL} game ticks, so the streams merge and keep flowing.
     */
    public static void tick(Level level, BlockPos pos, SemaTableBlockEntity table) {
        if (!(level instanceof ClientLevel clientLevel) || !table.isCycling() || level.getGameTime() % EMIT_INTERVAL != 0) {
            return;
        }

        // The table's cycling state and the vases' contents reach the client at different times. The server stops the cycle a tick after
        // a vase runs dry, and the vase may be synced before that. So the emit checks the plan against the vases' current contents:
        // it needs both vases to hold a measure, and the join to be ready. An empty vase has the default colour, never a stream colour.
        SemaTableBlockEntity.Plan plan = table.plan(level);
        if (!plan.ready() || plan.base().isEmpty() || plan.addition().isEmpty()) {
            return;
        }

        SemaTableBlockEntity.Vases vases = plan.vases();
        double now = ChainColors.currentTime();
        emit(clientLevel, pos, vases.base().getBlockPos(), ChainColors.colorAt(plan.base().chain(), now), LOTUS_RIM_Y, LOTUS_SIDE);
        emit(clientLevel, pos, vases.addition().getBlockPos(), ChainColors.colorAt(plan.addition().chain(), now), PAPYRUS_TOP_Y, PAPYRUS_SIDE);
    }

    /**
     * Spawns the stream of one vase into the table. The stream leaves the centre of the vase at the given height and rises straight up to
     * the peak. The corner at the peak is rounded, so the stream turns over the table in an arc. It then spirals down over the table centre,
     * and drops onto the lid.
     * <p>
     * The launch is straight up: without a direction the library launches the stream sideways from its seed, which can carry it into a
     * wall. The via points and the tight waypoint reach with leg stiffness keep the rise and the drop vertical.
     *
     * @param table the position of the Sema Table.
     * @param vasePos the position of the vase beside the table.
     * @param color the colour of the chain in the vase, which is never the colour of an empty vase.
     * @param y     the height of the start of the stream on the vase, in blocks above the bottom of the vase.
     * @param side  the name of the vase's side of the table, part of the stream key.
     */
    private static void emit(ClientLevel level, BlockPos table, BlockPos vasePos, int color, double y, String side) {
        double baseY = table.getY();

        Vec3 start = Vec3.atLowerCornerOf(vasePos).add(0.5D, y, 0.5D);
        Vec3 centre = Vec3.atLowerCornerOf(table).add(0.5D, 0.0D, 0.5D);
        Vec3 lift = new Vec3(start.x, baseY + PEAK_Y, start.z);
        Vec3 twirlCentre = new Vec3(centre.x, baseY, centre.z);
        Vec3 twirlEnd = new Vec3(centre.x, baseY + TWIRL_END_Y, centre.z);
        Vec3 end = new Vec3(centre.x, baseY + LID_Y, centre.z);

        EssentiaStreamParticleOptions options = EssentiaStreamParticleOptions.builder(color)
                .key(streamKey(table, vasePos, side))
                .from(start)
                .launchDirection(UP)
                .via(lift)
                .twirl(twirlCentre, TWIRL_RADIUS, TWIRL_TURNS, (float) (baseY + PEAK_Y), (float) (baseY + TWIRL_END_Y))
                .via(twirlEnd)
                .to(end)
                .radius(RADIUS)
                .speed(SPEED)
                .extend(0)
                .waypointReach(WAYPOINT_REACH)
                .legStiffness(LEG_STIFFNESS)
                .cornerRadius(CORNER_RADIUS)
                .anchorTail(true)
                .build();
        EssentiaStreams.spawn(level, options);
    }

    /**
     * The key of a vase's stream: one per table, vase and side. Emits with the same key extend the live stream, across cycles and short
     * pauses, and a moved vase gets a new key and route. The key holds the vase position, because the route starts there.
     *
     * @return the key, in the form {@code principiamagica:sema/<table>/<side>/<vase>}, with the positions as packed longs.
     */
    private static String streamKey(BlockPos table, BlockPos vasePos, String side) {
        return "principiamagica:sema/" + table.asLong() + "/" + side + "/" + vasePos.asLong();
    }
}
