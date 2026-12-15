// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.content.sight.ClientSight;
import com.klikli_dev.principiamagica.content.sight.KohlPerks;
import com.klikli_dev.principiamagica.content.sight.OreSense;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.List;

/**
 * The state of the ore sense: the ores around the player that the Silt perk of kohl makeup senses, see {@link OreSense}. Each completed scan
 * is handed to {@link SightGlints#setOreGlints}, so the ores glint through the cover like the suspicious blocks, warm-tinted, see
 * {@link SightSparkleRenderer}.
 * <p>
 * A scan is staggered across ticks, see {@link OreSense.Scanner}: each tick spends a budget of section palettes and matching blocks on the
 * pass in progress, around the centre snapshotted when the pass started. If the player moves further than the radius from that centre, the
 * pass restarts around the player. The results of a pass are applied only when it completes, and the previous scan's glints stay drawn while
 * it runs, so there is no flicker. A mined or placed ore is seen at the next completed pass, which starts
 * {@link #SCAN_INTERVAL_TICKS} ticks after the previous one finished. Nothing is scanned unless the Sight is active and the perk is present.
 * <p>
 * Client only, and not covered by GameTests. The scan it drives is tested, see {@code OreSense}.
 */
public final class SightOres {

    /**
     * Ticks between a completed scan and the start of the next one.
     */
    static final int SCAN_INTERVAL_TICKS = 20;

    /**
     * Budget of one tick of a running scan: section-palette checks, plus block checks in matching sections only.
     */
    static final int BLOCKS_PER_TICK = 512;

    private static List<BlockPos> positions = List.of();

    private static OreSense.Scanner scan;

    private static int scansIn;

    private SightOres() {
    }

    /**
     * @return the sensed ores of the last completed scan, nearest first.
     */
    public static List<BlockPos> positions() {
        return positions;
    }

    /**
     * Drops every sensed ore at once, retiring their glints so they fade out, and abandons any scan in progress. Called when the Sight is
     * lost and when the player logs out. With nothing stored and no scan running it only clears plain fields, so calling it every tick while
     * inactive allocates nothing.
     */
    public static void reset() {
        scan = null;
        scansIn = 0;
        if (!positions.isEmpty()) {
            positions = List.of();
            SightGlints.setOreGlints(List.of());
        }
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            reset();
            return;
        }
        if (!ClientSight.isActive()) {
            reset();
            return;
        }

        BlockPos playerPos = minecraft.player.blockPosition();
        if (scan != null) {
            if (scan.movedBeyond(playerPos)) {
                scan.reset(playerPos, scan.radius());
            }
            if (scan.advance(minecraft.level, BLOCKS_PER_TICK)) {
                publish();
            }
            return;
        }

        if (--scansIn > 0) {
            return;
        }
        // The perk radius is read only here, when a pass is about to start: ticks between passes and ticks of a running
        // pass (which uses its snapshot radius) never read it, and with no Silt and nothing stored the next check is a
        // scan interval away.
        int radius = KohlPerks.active(minecraft.player).oreSenseRadius();
        if (radius <= 0) {
            if (!positions.isEmpty()) {
                reset();
            } else {
                scansIn = SCAN_INTERVAL_TICKS;
            }
            return;
        }
        scan = new OreSense.Scanner(playerPos, radius);
        if (scan.advance(minecraft.level, BLOCKS_PER_TICK)) {
            publish();
        }
    }

    /**
     * Applies the completed pass: its ores become the sensed ores, and become or cease to be glints.
     */
    private static void publish() {
        positions = scan.results();
        SightGlints.setOreGlints(positions);
        scan = null;
        scansIn = SCAN_INTERVAL_TICKS;
    }
}
