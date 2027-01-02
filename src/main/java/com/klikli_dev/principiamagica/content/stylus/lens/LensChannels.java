// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.lens;

import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusItem;
import com.klikli_dev.principiamagica.content.stylus.item.StylusCollet;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-player state of a continuous Casting Stylus lens channel. The channel lives as long as the item use lives;
 * component changes (light, mode, lens) continue the same use and reset the lens-local state cleanly.
 */
public final class LensChannels {

    public static final class Session {
        public final StylusLensKind lens;
        public final StylusLightMode mode;
        public final int startElapsed;
        public boolean weakNotified;
        public @Nullable BlockPos cutPos;
        public int cutStage = -1;
        /**
         * Prepaid fractional light (in hundredths of a Ka, 0..99) carried between Cleaving payments in this channel.
         * Cleared whenever the channel stops, the lens or Solar/Lunar mode changes, the collet changes, or the player
         * disconnects, so it never leaks or carries over between players, styluses or modes.
         */
        public int cleavingCreditHundredths;
        public @Nullable StylusCollet cleavingCollet;

        Session(StylusLensKind lens, StylusLightMode mode, int startElapsed) {
            this.lens = lens;
            this.mode = mode;
            this.startElapsed = startElapsed;
        }
    }

    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

    private LensChannels() {
    }

    public static @Nullable Session session(ServerPlayer player) {
        return SESSIONS.get(player.getUUID());
    }

    /**
     * Returns the session matching the current lens and mode, creating it (and resetting the previous lens state) when
     * the channel just started or the lens/mode changed while the use is held.
     */
    public static Session obtain(ServerPlayer player, StylusLensKind lens, StylusLightMode mode, int elapsedTicks) {
        UUID id = player.getUUID();
        Session current = SESSIONS.get(id);
        if (current != null && current.lens == lens && current.mode == mode) {
            return current;
        }
        if (current != null) {
            resetLensState(player, current);
        }
        Session next = new Session(lens, mode, elapsedTicks);
        SESSIONS.put(id, next);
        return next;
    }

    public static void reportStarved(ServerPlayer player, @Nullable Session session, StylusLightMode mode) {
        if (session != null) {
            if (session.weakNotified) {
                return;
            }
            session.weakNotified = true;
        }
        player.sendOverlayMessage(Component.translatable("message.principiamagica.stylus.not_enough_light",
                mode.displayName()));
    }

    public static void clearWeak(@Nullable Session session) {
        if (session != null) {
            session.weakNotified = false;
        }
    }

    public static void stop(ServerPlayer player) {
        Session session = SESSIONS.remove(player.getUUID());
        if (session != null) {
            resetLensState(player, session);
        }
    }

    public static void resetLensState(ServerPlayer player, Session session) {
        if (session.lens == StylusLensKind.CLEAVING) {
            CleavingLens.clearProgress(player);
        }
    }

    /**
     * Drops a channel whose use ended without a release hook (item swapped or hand changed).
     */
    public static void onPlayerTick(ServerPlayer player) {
        if (!SESSIONS.containsKey(player.getUUID())) {
            return;
        }
        ItemStack useItem = player.getUseItem();
        boolean valid = player.isUsingItem() && !useItem.isEmpty()
                && useItem.getItem() instanceof CastingStylusItem
                && CastingStylusData.activeLens(useItem)
                .filter(lens -> StylusLensBalance.isChanneled(lens, CastingStylusData.activeMode(useItem)))
                .isPresent();
        if (!valid) {
            stop(player);
            if (player.isUsingItem() && !(useItem.getItem() instanceof CastingStylusItem)) {
                player.stopUsingItem();
            }
        }
    }

    public static void clearPlayerState(UUID playerId) {
        SESSIONS.remove(playerId);
    }
}
