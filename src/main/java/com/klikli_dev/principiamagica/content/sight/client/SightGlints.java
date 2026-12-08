// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.content.sight.ClientSight;
import com.klikli_dev.principiamagica.content.sight.SightGlintRule;
import com.klikli_dev.principiamagica.content.sight.SightSparkleShell;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * The state of the Sight glint: the suspicious blocks that glint through cover, see {@link SightGlintRule}, and the sparkle shell of each of them,
 * see {@link SightSparkleShell}. {@link SightSparkleRenderer} draws the shells, and this class ticks them.
 * <p>
 * The scan is incremental and cached. Each client tick checks a budget of blocks from a cube around the player, the sweep, and keeps the
 * glints it finds. A sweep of the cube takes {@code volume / budget} ticks, so a block change is seen within one sweep, without a hook on
 * block updates. Nothing is scanned unless the Sight is active, and a radius of zero turns the glint off.
 * <p>
 * A glint that is lost, by a block change, by leaving the cube, or by the Sight ending, is not removed at once. It is retired and fades out over
 * {@link #FADE_TICKS}, so the frame does not pop. A new glint fades in the same way. Only the {@link #MAX_FRAMES} nearest glints are drawn, so
 * the frame count stays bounded.
 * <p>
 * Client only, and not covered by GameTests. The rule it calls is tested, see {@code SightGlintGameTests}.
 */
public final class SightGlints {

    /**
     * Ticks for a glint to fade in fully, or out fully.
     */
    static final int FADE_TICKS = 10;

    /**
     * The most frames drawn at once. Only the nearest glints are drawn.
     */
    static final int MAX_FRAMES = 32;

    /**
     * The glints found so far: the suspicious block to its glint.
     */
    private static final Map<BlockPos, Glint> GLINTS = new HashMap<>();

    /**
     * The glints that are fading out: lost, but not yet gone.
     */
    private static final List<Glint> RETIRING = new ArrayList<>();

    /**
     * The glints drawn this tick, nearest first, and their squared distances to the player. Filled by {@link #selectFrames}.
     */
    private static final Glint[] FRAMES = new Glint[MAX_FRAMES];
    private static final double[] FRAME_DISTANCE_SQR = new double[MAX_FRAMES];
    private static int frameCount;

    /**
     * The radius and the centre of the running sweep. The centre is fixed for one sweep, so that a sweep covers one box.
     */
    private static int sweepRadius;
    private static BlockPos sweepCentre = BlockPos.ZERO;
    private static int sweepCursor;

    private SightGlints() {
    }

    /**
     * Drops every glint at once, with no fade. Called when the player logs out.
     */
    public static void reset() {
        GLINTS.clear();
        RETIRING.clear();
        frameCount = 0;
        sweepRadius = 0;
        sweepCursor = 0;
    }

    /**
     * Retires every glint, so they fade out, and restarts the sweep. Called when the Sight is lost.
     */
    public static void retireAll() {
        for (Glint glint : GLINTS.values()) {
            retire(glint);
        }
        GLINTS.clear();
        sweepRadius = 0;
        sweepCursor = 0;
    }

    /**
     * @return how many glints are drawn this tick, see {@link #frame}.
     */
    static int frameCount() {
        return frameCount;
    }

    /**
     * @return the glint at the index, nearest first, below {@link #frameCount()}.
     */
    static Glint frame(int index) {
        return FRAMES[index];
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null) {
            reset();
            return;
        }

        BlockPos playerPos = player.blockPosition();
        int radius = ClientConfig.SIGHT_GLINT_RADIUS.get();
        if (!ClientSight.isActive() || radius <= 0) {
            retireAll();
        } else {
            if (radius != sweepRadius) {
                retireAll();
                sweepRadius = radius;
                sweepCentre = playerPos;
            }
            sweep(level, playerPos, ClientConfig.SIGHT_GLINT_BUDGET.get());
        }

        fade();
        selectFrames(playerPos);
        tickShells();
    }

    /**
     * Checks up to {@code budget} blocks of the cube around the sweep centre, and records or forgets their glint. When the cube is done, the next
     * sweep starts around the player, and glints that lie outside the new cube are retired.
     */
    private static void sweep(ClientLevel level, BlockPos playerPos, int budget) {
        int side = 2 * sweepRadius + 1;
        int volume = side * side * side;
        for (int step = 0; step < budget; step++) {
            BlockPos pos = offset(sweepCentre, sweepCursor, side);
            if (SightGlintRule.anchor(level, pos).isPresent()) {
                if (!GLINTS.containsKey(pos)) {
                    GLINTS.put(pos, new Glint(pos));
                }
            } else {
                Glint lost = GLINTS.remove(pos);
                if (lost != null) {
                    retire(lost);
                }
            }

            sweepCursor++;
            if (sweepCursor >= volume) {
                sweepCursor = 0;
                sweepCentre = playerPos;
                Iterator<Glint> glints = GLINTS.values().iterator();
                while (glints.hasNext()) {
                    Glint glint = glints.next();
                    if (!inCube(glint.target, playerPos, sweepRadius)) {
                        glints.remove();
                        retire(glint);
                    }
                }
            }
        }
    }

    private static void retire(Glint glint) {
        glint.retiring = true;
        RETIRING.add(glint);
    }

    /**
     * Moves the fades on by one tick: the live glints fade in, the retiring glints fade out and are dropped when they are gone.
     */
    private static void fade() {
        float step = 1.0F / FADE_TICKS;
        for (Glint glint : GLINTS.values()) {
            glint.fade = Math.min(1.0F, glint.fade + step);
        }
        for (int i = RETIRING.size() - 1; i >= 0; i--) {
            Glint glint = RETIRING.get(i);
            glint.fade -= step;
            if (glint.fade <= 0.0F) {
                RETIRING.remove(i);
            }
        }
    }

    /**
     * Picks the {@link #MAX_FRAMES} glints nearest the player, live and retiring, into {@link #FRAMES}, nearest first.
     */
    private static void selectFrames(BlockPos playerPos) {
        frameCount = 0;
        for (Glint glint : GLINTS.values()) {
            consider(glint, playerPos);
        }
        for (Glint glint : RETIRING) {
            consider(glint, playerPos);
        }
    }

    /**
     * Inserts the glint into the nearest frames, if it is nearer than the farthest frame or there is room. Keeps the frames sorted by distance.
     */
    private static void consider(Glint glint, BlockPos playerPos) {
        double distanceSqr = glint.target.distSqr(playerPos);
        int index;
        if (frameCount < MAX_FRAMES) {
            index = frameCount++;
        } else if (distanceSqr < FRAME_DISTANCE_SQR[MAX_FRAMES - 1]) {
            index = MAX_FRAMES - 1;
        } else {
            return;
        }

        while (index > 0 && FRAME_DISTANCE_SQR[index - 1] > distanceSqr) {
            FRAMES[index] = FRAMES[index - 1];
            FRAME_DISTANCE_SQR[index] = FRAME_DISTANCE_SQR[index - 1];
            index--;
        }
        FRAMES[index] = glint;
        FRAME_DISTANCE_SQR[index] = distanceSqr;
    }

    /**
     * Ticks the sparkle shell of each drawn glint, so the sparkles twinkle and respawn. Only the drawn glints tick, which keeps the work bounded by
     * {@link #MAX_FRAMES}.
     */
    private static void tickShells() {
        for (int i = 0; i < frameCount; i++) {
            FRAMES[i].shell.tick();
        }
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

    /**
     * A suspicious block that glints, and how far it has faded in or out.
     */
    static final class Glint {
        final BlockPos target;

        /**
         * The sparkle shell of the glint, see {@link SightSparkleShell}. Its pattern is a function of the block, so it is the same each time the glint is found.
         */
        final SightSparkleShell shell;

        /**
         * 0 to 1: how far the glint has faded in. Retiring glints fade down to 0.
         */
        float fade;

        /**
         * True once the glint is lost and fading out.
         */
        boolean retiring;

        Glint(BlockPos target) {
            this.target = target;
            this.shell = new SightSparkleShell(target);
        }
    }
}
