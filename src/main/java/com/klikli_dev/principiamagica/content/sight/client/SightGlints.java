// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.content.sight.ClientSight;
import com.klikli_dev.principiamagica.content.sight.SightGlintRule;
import com.klikli_dev.principiamagica.content.sight.SightPulse;
import com.klikli_dev.principiamagica.content.sight.SightSparkles;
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
 * The state of the Sight glint: the suspicious blocks that glint through cover, see {@link SightGlintRule}, the ores the Silt perk senses, see
 * {@link SightOres}, and the sparkles of each of them, see {@link SightSparkles}. {@link SightSparkleRenderer} draws the sparkles, and this class
 * ticks them.
 * <p>
 * The scan is incremental and cached. Each client tick spends a budget on section palettes and on blocks of matching sections from a cube
 * around the player, the sweep, see {@link SightGlintRule.Scanner}, and keeps the glints it finds. Sections whose palette holds no suspicious
 * block, air-only sections, and unloaded chunks are skipped whole, and any glint stored in a skipped section is retired, so no stale glint
 * lingers there. A sweep of the cube takes a number of ticks set by the budget, so a block change is seen within one sweep, without a hook on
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
     * The glints of the sensed ores, fed in by {@link SightOres} at each of its scans, see {@link #setOreGlints}. Drawn and faded like the
     * suspicious glints, only warm-tinted, see {@link SightSparkleRenderer}.
     */
    private static final Map<BlockPos, Glint> ORE_GLINTS = new HashMap<>();

    /**
     * The timed glints of a Casting Stylus Revealing Pulse. They live independently of the Sight and expire after the
     * duration carried by the pulse.
     */
    private static final Map<BlockPos, Glint> PULSE_GLINTS = new HashMap<>();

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
    private static SightGlintRule.Scanner sweepScanner;

    /**
     * Reconciles each visited block with the suspicious glints, and retires the glints of each skipped section: an ore
     * mined or a suspicious block dug away leaves its section palette without a match, and the stored glint must fade
     * even though its blocks are no longer visited.
     */
    private static final SightGlintRule.Visitor GLINT_VISITOR = new SightGlintRule.Visitor() {
        @Override
        public void visit(BlockPos.MutableBlockPos pos, boolean glints) {
            if (glints) {
                if (!GLINTS.containsKey(pos)) {
                    BlockPos target = pos.immutable();
                    PULSE_GLINTS.remove(target);
                    GLINTS.put(target, new Glint(target));
                }
            } else {
                Glint lost = GLINTS.remove(pos);
                if (lost != null) {
                    retire(lost);
                }
            }
        }

        @Override
        public void skipped(int sectionX, int sectionY, int sectionZ) {
            if (GLINTS.isEmpty()) {
                return;
            }
            Iterator<Glint> glints = GLINTS.values().iterator();
            while (glints.hasNext()) {
                Glint glint = glints.next();
                BlockPos target = glint.target;
                if ((target.getX() >> 4) == sectionX && (target.getY() >> 4) == sectionY
                        && (target.getZ() >> 4) == sectionZ) {
                    glints.remove();
                    retire(glint);
                }
            }
        }
    };

    private SightGlints() {
    }

    /**
     * Drops every glint at once, with no fade. Called when the player logs out.
     */
    public static void reset() {
        GLINTS.clear();
        ORE_GLINTS.clear();
        PULSE_GLINTS.clear();
        RETIRING.clear();
        frameCount = 0;
        sweepRadius = 0;
        sweepScanner = null;
    }

    /**
     * Retires every glint, so they fade out, and restarts the sweep. Called when the Sight is lost.
     */
    public static void retireAll() {
        retireSightGlints();
        sweepRadius = 0;
        sweepScanner = null;
    }

    private static void retireSightGlints() {
        for (Glint glint : GLINTS.values()) {
            retire(glint);
        }
        GLINTS.clear();
        for (Glint glint : ORE_GLINTS.values()) {
            retire(glint);
        }
        ORE_GLINTS.clear();
    }

    /**
     * Replaces the pulse glints with a new Revealing Pulse result, keeping the normal Sight glints untouched.
     */
    public static void setPulseGlints(List<SightPulse.Hit> hits, int durationTicks) {
        Minecraft minecraft = Minecraft.getInstance();
        long expireTick = (minecraft.level == null ? 0L : minecraft.level.getGameTime()) + Math.max(1, durationTicks);
        Map<BlockPos, SightPulse.Category> wanted = new HashMap<>();
        for (SightPulse.Hit hit : hits) {
            wanted.put(hit.pos().immutable(), hit.category());
        }
        Iterator<Glint> existing = PULSE_GLINTS.values().iterator();
        while (existing.hasNext()) {
            Glint glint = existing.next();
            SightPulse.Category category = wanted.remove(glint.target);
            if (category == null || isActiveSightGlint(glint.target)) {
                existing.remove();
                if (category == null) {
                    retire(glint);
                }
            } else {
                glint.category = category;
                glint.expireTick = expireTick;
            }
        }
        wanted.forEach((pos, category) -> {
            if (!isActiveSightGlint(pos)) {
                PULSE_GLINTS.put(pos, new Glint(pos, category, expireTick));
            }
        });
    }

    private static boolean isActiveSightGlint(BlockPos pos) {
        return GLINTS.containsKey(pos) || ORE_GLINTS.containsKey(pos);
    }

    /**
     * Reconciles the ore glints with one scan of the ore sense, see {@link SightOres}: an ore that is new gets a glint, which fades in, and an
     * ore the scan no longer reports, by being mined, by leaving the radius, or by the perk ending, is retired and fades out. Called at each scan,
     * so a mined or placed ore is seen at the next scan.
     *
     * @param positions the sensed ores of the scan, nearest first.
     */
    public static void setOreGlints(List<BlockPos> positions) {
        // The scan reports at most a frameful of ores, so a plain contains over its list needs no set allocation, and
        // clearing an empty map is a no-op.
        Iterator<Glint> ores = ORE_GLINTS.values().iterator();
        while (ores.hasNext()) {
            Glint glint = ores.next();
            if (!positions.contains(glint.target)) {
                ores.remove();
                retire(glint);
            }
        }
        for (BlockPos pos : positions) {
            if (!ORE_GLINTS.containsKey(pos)) {
                BlockPos target = pos.immutable();
                PULSE_GLINTS.remove(target);
                ORE_GLINTS.put(target, new Glint(target, SightPulse.Category.ORE));
            }
        }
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
            if (hasAnyGlint() || sweepScanner != null || frameCount != 0) {
                reset();
            }
            return;
        }

        long gameTime = level.getGameTime();
        boolean senseActive = ClientSight.isActive();
        int radius = senseActive ? ClientConfig.SIGHT_GLINT_RADIUS.get() : 0;
        if (!senseActive || radius <= 0) {
            retireAndFadeOut(player, gameTime);
            return;
        }

        BlockPos playerPos = player.blockPosition();
        if (radius != sweepRadius) {
            retireAll();
            sweepRadius = radius;
            sweepCentre = playerPos.immutable();
            sweepScanner = new SightGlintRule.Scanner(sweepCentre, radius);
        } else if (sweepScanner == null) {
            sweepCentre = playerPos.immutable();
            sweepScanner = new SightGlintRule.Scanner(sweepCentre, radius);
        } else if (!inCube(playerPos, sweepCentre, sweepRadius)) {
            // The player drifted out of the cube being swept: restart the sweep around the player instead of waiting
            // for the wrap, and retire the glints the new cube no longer covers.
            sweepCentre = playerPos.immutable();
            sweepScanner.reset(sweepCentre, sweepRadius);
            retireOutsideCube(sweepCentre, sweepRadius);
        }
        sweep(level, playerPos, ClientConfig.SIGHT_GLINT_BUDGET.get());
        expirePulseGlints(gameTime);

        fade();
        selectFrames(playerPos);
        tickSparkles();
    }

    /**
     * @return true if any glint is live or fading out.
     */
    private static boolean hasAnyGlint() {
        return !GLINTS.isEmpty() || !ORE_GLINTS.isEmpty() || !PULSE_GLINTS.isEmpty() || !RETIRING.isEmpty();
    }

    /**
     * The inactive path: retire every live Sight glint once, keep pulse glints alive until they expire, then advance
     * the fade of the retiring ones. When nothing is stored and nothing is retiring, returns without touching the
     * config, the player position, or any collection, so an inactive tick allocates nothing and loops over nothing.
     */
    private static void retireAndFadeOut(LocalPlayer player, long gameTime) {
        if (!GLINTS.isEmpty() || !ORE_GLINTS.isEmpty()) {
            retireSightGlints();
        }
        sweepRadius = 0;
        sweepScanner = null;
        expirePulseGlints(gameTime);
        if (RETIRING.isEmpty() && PULSE_GLINTS.isEmpty()) {
            frameCount = 0;
            return;
        }
        BlockPos playerPos = player.blockPosition();
        fade();
        selectFrames(playerPos);
        tickSparkles();
    }

    private static void expirePulseGlints(long gameTime) {
        if (PULSE_GLINTS.isEmpty()) {
            return;
        }
        Iterator<Glint> pulse = PULSE_GLINTS.values().iterator();
        while (pulse.hasNext()) {
            Glint glint = pulse.next();
            if (gameTime >= glint.expireTick) {
                pulse.remove();
                retire(glint);
            }
        }
    }

    /**
     * Spends up to {@code budget} section palettes and matching blocks of the cube around the sweep centre, and records
     * or forgets their glint through {@link #GLINT_VISITOR}. When the cube is done, the next sweep starts around the
     * player, and glints that lie outside the new cube are retired.
     */
    private static void sweep(ClientLevel level, BlockPos playerPos, int budget) {
        if (sweepScanner.advance(level, budget, GLINT_VISITOR)) {
            sweepCentre = playerPos.immutable();
            sweepScanner.reset(sweepCentre, sweepRadius);
            retireOutsideCube(sweepCentre, sweepRadius);
        }
    }

    private static void retireOutsideCube(BlockPos centre, int radius) {
        Iterator<Glint> glints = GLINTS.values().iterator();
        while (glints.hasNext()) {
            Glint glint = glints.next();
            if (!inCube(glint.target, centre, radius)) {
                glints.remove();
                retire(glint);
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
        for (Glint glint : ORE_GLINTS.values()) {
            glint.fade = Math.min(1.0F, glint.fade + step);
        }
        for (Glint glint : PULSE_GLINTS.values()) {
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
        for (Glint glint : ORE_GLINTS.values()) {
            consider(glint, playerPos);
        }
        for (Glint glint : PULSE_GLINTS.values()) {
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
     * Ticks the sparkles of each drawn glint, so they twinkle and respawn. Only the drawn glints tick, which keeps the work bounded by
     * {@link #MAX_FRAMES}.
     */
    private static void tickSparkles() {
        for (int i = 0; i < frameCount; i++) {
            FRAMES[i].sparkles.tick();
        }
    }

    private static boolean inCube(BlockPos pos, BlockPos centre, int radius) {
        return Math.abs(pos.getX() - centre.getX()) <= radius
                && Math.abs(pos.getY() - centre.getY()) <= radius
                && Math.abs(pos.getZ() - centre.getZ()) <= radius;
    }

    /**
     * A block that glints, and how far it has faded in or out. An ore glint is a sensed ore, see {@link SightOres}; a plain glint is a suspicious
     * block, see {@link SightGlintRule}.
     */
    static final class Glint {
        final BlockPos target;

        /**
         * The tint category shown by the renderer: suspicious blue-white, warm ore gold, or mint container sparkles.
         */
        SightPulse.Category category;

        /**
         * The sparkles of the glint, see {@link SightSparkles}. Their pattern is a function of the block, so it is the same each time the glint is found.
         */
        final SightSparkles sparkles;

        /**
         * 0 to 1: how far the glint has faded in. Retiring glints fade down to 0.
         */
        float fade;

        /**
         * True once the glint is lost and fading out.
         */
        boolean retiring;

        /**
         * The game time at which a pulse glint expires; unused by Sight glints.
         */
        long expireTick;

        Glint(BlockPos target) {
            this(target, SightPulse.Category.SUSPICIOUS, Long.MAX_VALUE);
        }

        Glint(BlockPos target, SightPulse.Category category) {
            this(target, category, Long.MAX_VALUE);
        }

        Glint(BlockPos target, SightPulse.Category category, long expireTick) {
            this.target = target;
            this.category = category;
            this.expireTick = expireTick;
            this.sparkles = new SightSparkles(target);
        }
    }
}
