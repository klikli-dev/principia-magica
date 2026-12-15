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
 * The state of the ore sense: the ores around the player that the Silt perk of kohl makeup senses, see {@link OreSense}. Each scan is handed to
 * {@link SightGlints#setOreGlints}, so the ores glint through the cover like the suspicious blocks, warm-tinted, see {@link SightSparkleRenderer}.
 * The scan runs about every {@link #SCAN_INTERVAL_TICKS} ticks, not every frame, and only while the Sight is active and the perk is present. A mined
 * or placed ore is seen at the next scan.
 * <p>
 * Client only, and not covered by GameTests. The scan it calls is tested, see {@code OreSense}.
 */
public final class SightOres {

    /**
     * Ticks between two scans of the ore sense.
     */
    static final int SCAN_INTERVAL_TICKS = 20;

    private static List<BlockPos> positions = List.of();

    private static int scansIn;

    private SightOres() {
    }

    /**
     * @return the sensed ores of the last scan, nearest first.
     */
    public static List<BlockPos> positions() {
        return positions;
    }

    /**
     * Drops every sensed ore at once, retiring their glints so they fade out. Called when the Sight is lost and when the player logs out.
     */
    public static void reset() {
        positions = List.of();
        scansIn = 0;
        SightGlints.setOreGlints(List.of());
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

        int radius = KohlPerks.active(minecraft.player).oreSenseRadius();
        if (radius <= 0) {
            reset();
            return;
        }

        if (--scansIn > 0) {
            return;
        }
        scansIn = SCAN_INTERVAL_TICKS;
        positions = OreSense.find(minecraft.level, minecraft.player.blockPosition(), radius);
        SightGlints.setOreGlints(positions);
    }
}
