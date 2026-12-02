// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.magicparticleslib.premade.particle.essentiastream.EssentiaStreamParticleOptions;
import com.klikli_dev.magicparticleslib.premade.particle.essentiastream.EssentiaStreams;
import com.klikli_dev.principiamagica.content.libation.sema.SemaTableBlockEntity;
import com.klikli_dev.principiamagica.content.libation.vessel.VesselBlockEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Client-only essentia streams of the Sema Table: while its cycle runs, the Lotus Vase and the Papyrus Vase beside it each send a stream
 * into the table, coloured with their own chain.
 * <p>
 * The streams match the Everfull Urn stream of Thaumaturge: the same radius and speed, and a spawn that merges into a live stream every
 * {@link #EMIT_INTERVAL} ticks. The route is fixed: from the centre of the vase straight up to a peak above the table, across over the
 * table, and straight down onto the lid at its centre.
 * <p>
 * The streams are spawned every {@link #EMIT_INTERVAL} ticks. Spawning the same endpoints and colour again while a stream is alive extends
 * that stream instead of stacking a new one, so this interval keeps each stream running without growing it. Once the cycle stops, nothing
 * is spawned and the streams drain into the table.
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
     * Body length in ticks of travel, and the extension of a merge in ticks. The library adds at least five ticks per merge.
     */
    private static final int BODY_TICKS = 14;
    private static final int EXTEND_TICKS = 0;

    /**
     * Heights in blocks, relative to the bottom of the table. The vases and the table share one bottom.
     */
    private static final double LOTUS_RIM_Y = 12.0D / 16.0D;
    private static final double PAPYRUS_TOP_Y = 1.0D;
    /**
     * The top of the table, where the stream ends.
     */
    private static final double LID_Y = 12.0D / 16.0D;
    /**
     * Height of the centre line at the top of the arc. The library's turn overshoots this slightly, and the body radius adds about
     * {@link #RADIUS} above the centre line, so the visible top is about one block above the Papyrus top, at y 2.0.
     */
    private static final double PEAK_Y = 1.6D;
    /**
     * Height of the centre line over the table centre, on the way down. The drop starts here, so the stream comes down onto the lid.
     */
    private static final double DROP_Y = 1.2D;
    private static final Vec3 UP = new Vec3(0.0D, 1.0D, 0.0D);

    private SemaTableEffects() {
    }

    /**
     * Spawns the streams of a running table. Only every {@link #EMIT_INTERVAL} game ticks, so the streams merge and keep flowing.
     */
    public static void tick(Level level, BlockPos pos, SemaTableBlockEntity table) {
        if (!(level instanceof ClientLevel clientLevel) || !table.isCycling() || level.getGameTime() % EMIT_INTERVAL != 0) {
            return;
        }

        SemaTableBlockEntity.Vases vases = SemaTableBlockEntity.vasesOf(level, pos);
        if (vases.invalid() != null || vases.base() == null || vases.addition() == null) {
            return;
        }

        emit(clientLevel, pos, vases.base(), LOTUS_RIM_Y);
        emit(clientLevel, pos, vases.addition(), PAPYRUS_TOP_Y);
    }

    /**
     * Spawns the stream of one vase into the table. The stream leaves the centre of the vase at the given height, rises straight up to
     * the peak, crosses over the table, and comes straight down onto the lid at the centre of the table.
     * <p>
     * The launch is set to straight up: without a direction the library launches the stream sideways from its seed, which can carry it
     * into a wall. The via points keep the lift and the drop vertical; the library's turns cut the corners slightly.
     *
     * @param table the position of the Sema Table.
     * @param vase  the vase beside the table.
     * @param y     the height of the start of the stream on the vase, in blocks above the bottom of the vase.
     */
    private static void emit(ClientLevel level, BlockPos table, VesselBlockEntity vase, double y) {
        BlockPos vasePos = vase.getBlockPos();
        double baseY = table.getY();

        Vec3 start = Vec3.atLowerCornerOf(vasePos).add(0.5D, y, 0.5D);
        Vec3 centre = Vec3.atLowerCornerOf(table).add(0.5D, 0.0D, 0.5D);
        Vec3 lift = new Vec3(start.x, baseY + PEAK_Y, start.z);
        Vec3 above = new Vec3(centre.x, baseY + PEAK_Y, centre.z);
        Vec3 drop = new Vec3(centre.x, baseY + DROP_Y, centre.z);
        Vec3 end = new Vec3(centre.x, baseY + LID_Y, centre.z);

        EssentiaStreamParticleOptions options = EssentiaStreamParticleOptions.builder(vase.getLibation().chain().color())
                .from(start)
                .launchDirection(UP)
                .via(lift)
                .via(above)
                .via(drop)
                .to(end)
                .radius(RADIUS)
                .speed(SPEED)
                .length(BODY_TICKS)
                .extend(EXTEND_TICKS)
                .build();
        EssentiaStreams.spawn(level, options);
    }
}
