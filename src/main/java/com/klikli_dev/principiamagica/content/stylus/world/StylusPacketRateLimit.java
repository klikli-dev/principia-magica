// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import net.minecraft.server.level.ServerPlayer;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Cheap per-player rate limits for the Casting Stylus custom packets that change state or trigger broadcasts. Burst
 * limits allow normal rapid scrolling and mode toggles while stopping packet floods; interval limits throttle
 * broadcast requests.
 */
public final class StylusPacketRateLimit {

    private static final int LENS_KEY_BURST = 4;
    private static final int ANCHOR_USE_BURST = 2;
    private static final int ANCHOR_UPDATE_INTERVAL_TICKS = 4;
    private static final int WARD_HIT_INTERVAL_TICKS = 4;

    private record Window(long tick, int count) {
    }

    private static final Map<UUID, Map<String, Window>> BURSTS = new ConcurrentHashMap<>();
    private static final Map<UUID, Map<String, Long>> INTERVALS = new ConcurrentHashMap<>();

    private StylusPacketRateLimit() {
    }

    public static boolean allowCycleLens(ServerPlayer player) {
        return allowBurst(player, "cycle_lens", LENS_KEY_BURST);
    }

    public static boolean allowToggleMode(ServerPlayer player) {
        return allowBurst(player, "toggle_mode", LENS_KEY_BURST);
    }

    public static boolean allowAnchorUse(ServerPlayer player) {
        return allowBurst(player, "anchor_use", ANCHOR_USE_BURST);
    }

    public static boolean allowAnchorUpdate(ServerPlayer player) {
        return allowInterval(player, "anchor_update", ANCHOR_UPDATE_INTERVAL_TICKS);
    }

    public static boolean allowWardHit(ServerPlayer player) {
        return allowInterval(player, "ward_hit", WARD_HIT_INTERVAL_TICKS);
    }

    public static void clearPlayer(UUID playerId) {
        BURSTS.remove(playerId);
        INTERVALS.remove(playerId);
    }

    private static boolean allowBurst(ServerPlayer player, String key, int maxPerTick) {
        long now = player.level().getGameTime();
        Map<String, Window> windows = BURSTS.computeIfAbsent(player.getUUID(), id -> new ConcurrentHashMap<>());
        Window window = windows.get(key);
        if (window == null || window.tick() != now) {
            windows.put(key, new Window(now, 1));
            return true;
        }
        if (window.count() >= maxPerTick) {
            return false;
        }
        windows.put(key, new Window(now, window.count() + 1));
        return true;
    }

    private static boolean allowInterval(ServerPlayer player, String key, int minTicks) {
        long now = player.level().getGameTime();
        Map<String, Long> intervals = INTERVALS.computeIfAbsent(player.getUUID(), id -> new ConcurrentHashMap<>());
        Long last = intervals.get(key);
        if (last != null && now - last < minTicks) {
            return false;
        }
        intervals.put(key, now);
        return true;
    }
}
