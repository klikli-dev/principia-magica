// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.client;

import com.klikli_dev.principiamagica.content.golem.workshop.info.WorkshopInfo;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Optional;

/**
 * The one snapshot the client holds for the crosshair: the answer for the block under the crosshair, if the server has answered. A change
 * of the target drops it, so a stale snapshot is never shown for another block. Client side only.
 */
public final class WorkshopInfoCache {

    private static @Nullable BlockPos target;
    private static int lastSlot = -1;
    private static Optional<WorkshopInfo> snapshot = Optional.empty();
    private static boolean answered;
    private static long lastAskGameTime = Long.MIN_VALUE;

    private WorkshopInfoCache() {
    }

    public static @Nullable BlockPos target() {
        return target;
    }

    public static boolean answered() {
        return answered;
    }

    /**
     * @return whether the current target has a snapshot, as opposed to an answered empty result
     */
    public static boolean hasSnapshot() {
        return answered && snapshot.isPresent();
    }

    public static long lastAskGameTime() {
        return lastAskGameTime;
    }

    public static int lastSlot() {
        return lastSlot;
    }

    /**
     * Records that a request for the target went out. A new target drops the previous answer, so the rows of one block are never shown for
     * another; asking the same target again keeps it until the new answer comes, unless the aimed shelf slot changed.
     */
    public static void markAsked(BlockPos pos, long gameTime) {
        markAsked(pos, gameTime, -1);
    }

    public static void markAsked(BlockPos pos, long gameTime, int slot) {
        if (!pos.equals(target)) {
            snapshot = Optional.empty();
            answered = false;
        } else if (slot != lastSlot) {
            snapshot = clearAimedSlot(snapshot);
        }
        target = pos.immutable();
        lastSlot = slot;
        lastAskGameTime = gameTime;
    }

    /**
     * Clears the stale aimed-slot row from a cached shelf snapshot while keeping its count row.
     */
    public static void clearShelfAim(BlockPos pos, int currentSlot) {
        if (pos.equals(target) && currentSlot != lastSlot) {
            snapshot = clearAimedSlot(snapshot);
        }
    }

    /**
     * Pure helper: drops a shelf snapshot's aimed slot and result while keeping its count and capacity.
     */
    public static Optional<WorkshopInfo> clearAimedSlot(Optional<WorkshopInfo> current) {
        if (current.isPresent() && current.get() instanceof WorkshopInfo.TabletShelf shelf
                && (shelf.aimedSlot() >= 0 || !shelf.aimedResult().isEmpty())) {
            return Optional.of(new WorkshopInfo.TabletShelf(shelf.count(), shelf.capacity(), -1, ItemStack.EMPTY));
        }
        return current;
    }

    /**
     * @return the snapshot for the position, if it is the current target and the server has answered
     */
    public static Optional<WorkshopInfo> snapshotAt(BlockPos pos) {
        return answered && pos.equals(target) ? snapshot : Optional.empty();
    }

    /**
     * Stores an answer, unless it is for a target the crosshair has left.
     */
    public static void answer(BlockPos pos, Optional<WorkshopInfo> info) {
        if (pos.equals(target)) {
            snapshot = info;
            answered = true;
        }
    }

    /**
     * Drops the cached snapshot and the target.
     */
    public static void drop() {
        target = null;
        lastSlot = -1;
        snapshot = Optional.empty();
        answered = false;
    }
}
