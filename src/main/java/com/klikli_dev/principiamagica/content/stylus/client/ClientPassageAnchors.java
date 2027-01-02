// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorColor;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorData;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorIcon;
import com.klikli_dev.principiamagica.network.messages.MessagePassageAnchorDelta;
import net.minecraft.core.BlockPos;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * The Travel Anchors of the player's current dimension as synced by the server. Kept independently of loaded chunks,
 * so the anchor chooser screen can list anchors anywhere in the dimension and update live.
 */
public final class ClientPassageAnchors {

    private static final Map<BlockPos, PassageAnchorData.AnchorEntry> ANCHORS = new LinkedHashMap<>();
    private static final List<PassageAnchorData.AnchorEntry> PENDING = new ArrayList<>();
    private static int pendingBatch;
    private static int pendingBatches;
    private static int revision;

    private ClientPassageAnchors() {
    }

    public static int revision() {
        return revision;
    }

    /**
     * Replaces the whole known anchor list with one complete sync message.
     */
    public static void receive(List<PassageAnchorData.AnchorEntry> entries) {
        ANCHORS.clear();
        if (entries != null) {
            for (PassageAnchorData.AnchorEntry entry : entries) {
                if (entry == null || entry.pos() == null || !isValidPos(entry.pos())) {
                    continue;
                }
                PassageAnchorData.AnchorEntry normalized =
                        new PassageAnchorData.AnchorEntry(entry.pos(), entry.name(), entry.icon(), entry.color());
                ANCHORS.put(normalized.pos(), normalized);
            }
        }
        revision++;
    }

    /**
     * Receives one batch of a possibly multi-message full sync. Batches are buffered and committed together when the
     * last batch arrives, so the client never observes a half-replaced list and no anchors are dropped by a fixed cap.
     */
    public static void receiveBatch(List<PassageAnchorData.AnchorEntry> entries, int batch, int batches) {
        if (entries == null || batches <= 0 || batch < 0 || batch >= batches) {
            return;
        }
        if (batch == 0) {
            PENDING.clear();
            pendingBatch = 0;
            pendingBatches = batches;
        } else if (pendingBatches != batches || pendingBatch != batch) {
            return;
        }
        PENDING.addAll(entries);
        pendingBatch++;
        if (pendingBatch == pendingBatches) {
            List<PassageAnchorData.AnchorEntry> complete = List.copyOf(PENDING);
            PENDING.clear();
            pendingBatch = 0;
            pendingBatches = 0;
            receive(complete);
        }
    }

    private static boolean isValidPos(BlockPos pos) {
        return Math.abs(pos.getX()) <= 30000000 && Math.abs(pos.getZ()) <= 30000000
                && Math.abs(pos.getY()) <= 20000000;
    }

    public static void applyDelta(MessagePassageAnchorDelta.Op op, PassageAnchorData.AnchorEntry entry) {
        if (op == null || entry == null || entry.pos() == null || !isValidPos(entry.pos())) {
            return;
        }
        PassageAnchorData.AnchorEntry normalized =
                new PassageAnchorData.AnchorEntry(entry.pos(), entry.name(), entry.icon(), entry.color());
        switch (op) {
            case ADD, RENAME -> ANCHORS.put(normalized.pos(), normalized);
            case REMOVE -> ANCHORS.remove(normalized.pos());
        }
        revision++;
    }

    public static void reset() {
        ANCHORS.clear();
        PENDING.clear();
        pendingBatch = 0;
        pendingBatches = 0;
        revision++;
    }

    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        reset();
    }

    public static void onClone(ClientPlayerNetworkEvent.Clone event) {
        reset();
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            reset();
        }
    }

    public static Map<BlockPos, PassageAnchorData.AnchorEntry> all() {
        return Collections.unmodifiableMap(ANCHORS);
    }

    public static Set<BlockPos> positions() {
        return Collections.unmodifiableSet(ANCHORS.keySet());
    }

    public static String name(BlockPos pos) {
        PassageAnchorData.AnchorEntry entry = ANCHORS.get(pos);
        return entry == null ? "" : entry.name();
    }

    public static String icon(BlockPos pos) {
        PassageAnchorData.AnchorEntry entry = ANCHORS.get(pos);
        return entry == null ? PassageAnchorIcon.DEFAULT_ID : entry.icon();
    }

    public static PassageAnchorIcon iconEnum(BlockPos pos) {
        return PassageAnchorIcon.fromId(icon(pos));
    }

    public static int color(BlockPos pos) {
        PassageAnchorData.AnchorEntry entry = ANCHORS.get(pos);
        return entry == null ? PassageAnchorColor.DEFAULT : entry.color();
    }

    public static List<PassageAnchorData.AnchorEntry> entries() {
        return new ArrayList<>(ANCHORS.values());
    }
}
