// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.content.sight.ClientSight;
import com.klikli_dev.principiamagica.content.sight.SightGlintRule;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/**
 * Draws the Sight glint: a faint gleam on the surface above each suspicious block that glints through cover, see {@link SightGlintRule}.
 * <p>
 * The scan is incremental and cached. Each client tick checks a budget of blocks from a cube around the player, the sweep, and keeps the
 * glints it finds. A sweep of the cube takes {@code volume / budget} ticks, so a block change is seen within one sweep, without a hook on
 * block updates. Nothing is scanned unless the Sight is active, and a radius of zero turns the glint off.
 * <p>
 * The glint is a particle, spawned at the surface above the cover. A particle is depth-tested, so a particle inside the cover would be hidden;
 * the surface is where the glint shows through. The particle is a stand-in for a proper sprite, see the art TODO in the book notes.
 * <p>
 * Client only, and not covered by GameTests. The rule it calls is tested, see {@code SightGlintGameTests}.
 */
public final class SightGlints {

    /**
     * Ticks between two gleams of the same glint, so the gleams are sparse and the glint reads as a shimmer, not a stream.
     */
    private static final int GLEAM_INTERVAL_TICKS = 16;

    /**
     * Gleams spawned in one tick at most, over all the glints, to keep the particle count bounded.
     */
    private static final int MAX_GLEAMS_PER_TICK = 24;

    /**
     * The sideways spread of a gleam from the centre of its surface block, in blocks.
     */
    private static final double GLEAM_SPREAD = 0.3D;

    /**
     * The glints found so far: the suspicious block to the air above its cover.
     */
    private static final Map<BlockPos, BlockPos> GLINTS = new HashMap<>();

    private static final RandomSource RANDOM = RandomSource.create();

    /**
     * The radius and the centre of the running sweep. The centre is fixed for one sweep, so that a sweep covers one box.
     */
    private static int sweepRadius;
    private static BlockPos sweepCentre = BlockPos.ZERO;
    private static int sweepCursor;

    private SightGlints() {
    }

    /**
     * Drops every glint and the sweep. Called when the Sight is lost, and when the player logs out.
     */
    public static void reset() {
        GLINTS.clear();
        sweepRadius = 0;
        sweepCursor = 0;
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        int radius = ClientConfig.SIGHT_GLINT_RADIUS.get();
        if (level == null || player == null || !ClientSight.isActive() || radius <= 0) {
            reset();
            return;
        }

        BlockPos playerPos = player.blockPosition();
        if (radius != sweepRadius) {
            GLINTS.clear();
            sweepRadius = radius;
            sweepCursor = 0;
            sweepCentre = playerPos;
        }

        sweep(level, playerPos, ClientConfig.SIGHT_GLINT_BUDGET.get());
        spawnGleams(level, playerPos);
    }

    /**
     * Checks up to {@code budget} blocks of the cube around the sweep centre, and records or forgets their glint. When the cube is done, the next
     * sweep starts around the player, and glints that lie outside the new cube are dropped.
     */
    private static void sweep(ClientLevel level, BlockPos playerPos, int budget) {
        int side = 2 * sweepRadius + 1;
        int volume = side * side * side;
        for (int step = 0; step < budget; step++) {
            BlockPos pos = offset(sweepCentre, sweepCursor, side);
            Optional<BlockPos> anchor = SightGlintRule.anchor(level, pos);
            if (anchor.isPresent()) {
                GLINTS.put(pos, anchor.get());
            } else {
                GLINTS.remove(pos);
            }

            sweepCursor++;
            if (sweepCursor >= volume) {
                sweepCursor = 0;
                sweepCentre = playerPos;
                GLINTS.keySet().removeIf(glint -> !inCube(glint, playerPos, sweepRadius));
            }
        }
    }

    /**
     * Spawns a gleam for some of the glints, each once in {@link #GLEAM_INTERVAL_TICKS}, with the phase spread over the glints.
     */
    private static void spawnGleams(ClientLevel level, BlockPos playerPos) {
        long time = level.getGameTime();
        int spawned = 0;
        for (Map.Entry<BlockPos, BlockPos> glint : GLINTS.entrySet()) {
            if (spawned >= MAX_GLEAMS_PER_TICK) {
                break;
            }
            BlockPos target = glint.getKey();
            if (!inCube(target, playerPos, sweepRadius) || Math.floorMod(time + target.hashCode(), GLEAM_INTERVAL_TICKS) != 0) {
                continue;
            }

            BlockPos surface = glint.getValue();
            double x = surface.getX() + 0.5D + spread();
            double y = surface.getY() + 0.1D;
            double z = surface.getZ() + 0.5D + spread();
            level.addParticle(ParticleTypes.END_ROD, x, y, z, 0.0D, 0.01D, 0.0D);
            spawned++;
        }
    }

    private static double spread() {
        return (RANDOM.nextDouble() - 0.5D) * 2.0D * GLEAM_SPREAD;
    }

    /**
     * @return the block at the index of the cube, counted in x, then y, then z, from the corner at minus the radius.
     */
    private static BlockPos offset(BlockPos centre, int index, int side) {
        int radius = (side - 1) / 2;
        int x = index % side - radius;
        int y = index / side % side - radius;
        int z = index / (side * side) - radius;
        return centre.offset(x, y, z);
    }

    private static boolean inCube(BlockPos pos, BlockPos centre, int radius) {
        return Math.abs(pos.getX() - centre.getX()) <= radius
                && Math.abs(pos.getY() - centre.getY()) <= radius
                && Math.abs(pos.getZ() - centre.getZ()) <= radius;
    }
}
