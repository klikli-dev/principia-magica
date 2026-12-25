// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopPreview;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import net.minecraft.client.Minecraft;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Optional;

/**
 * The client's copy of the order board: the last snapshot the server sent, and whether this player owns the workshop. The screen reads it, and is
 * rebuilt when it changes. Client side only.
 */
public final class ClientOrderBoard {

    /** How long a pick asked from JEI waits for the board to open: if the server refuses the open, the pick is dropped. */
    private static final long PICK_TICKS = 100L;

    private static Optional<WorkshopSnapshot> snapshot = Optional.empty();
    /** The board the snapshot is for: the board the open screen showed when the snapshot came. */
    private static Optional<GlobalPos> snapshotBoard = Optional.empty();
    private static boolean owner;
    private static List<WorkshopSnapshot.RecordRow> records = List.of();
    private static Optional<ItemStack> pick = Optional.empty();
    private static long pickSince;

    private ClientOrderBoard() {
    }

    /**
     * @return the last snapshot the server sent, or empty if the board has no workshop
     */
    public static Optional<WorkshopSnapshot> snapshot() {
        return snapshot;
    }

    /**
     * @return the board the last snapshot is for, or empty if it came with no board screen open
     */
    public static Optional<GlobalPos> snapshotBoard() {
        return snapshotBoard;
    }

    /**
     * Asks the board to open on an item: the recipe button's pick. The board selects the item when the server's snapshot arrives, see
     * {@link #receive}. Nothing is ordered by it.
     *
     * @param item the item to select, a stack of one
     */
    public static void request(ItemStack item) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        pick = Optional.of(item.copyWithCount(1));
        pickSince = level.getGameTime();
    }

    /**
     * @return whether this player owns the workshop, which decides whether the screen lets the player change its settings
     */
    public static boolean owner() {
        return owner;
    }

    /**
     * @return the waiting records this player may take, as the server sent them with the last snapshot
     */
    public static List<WorkshopSnapshot.RecordRow> records() {
        return records;
    }

    /**
     * Takes over the snapshot the server has just sent.
     *
     * @param received the new snapshot, or empty
     * @param isOwner  whether this player owns the workshop
     * @param waiting  the waiting records the player may take
     */
    public static void receive(Optional<WorkshopSnapshot> received, boolean isOwner, List<WorkshopSnapshot.RecordRow> waiting) {
        snapshot = received;
        owner = isOwner;
        records = List.copyOf(waiting);
        if (Minecraft.getInstance().screen instanceof OrderBoardScreen screen) {
            snapshotBoard = Optional.of(screen.board());
            screen.snapshotChanged();
            takePick().ifPresent(screen::pickFromJei);
        } else {
            snapshotBoard = Optional.empty();
        }
    }

    /**
     * @return the pending pick, if it was asked recently enough to still belong to this open
     */
    private static Optional<ItemStack> takePick() {
        Optional<ItemStack> taken = pick;
        pick = Optional.empty();
        Level level = Minecraft.getInstance().level;
        if (taken.isEmpty() || level == null || level.getGameTime() - pickSince > PICK_TICKS) {
            return Optional.empty();
        }
        return taken;
    }

    /**
     * Shows the server's reason for refusing an action on the open board.
     *
     * @param outcome the refusal
     */
    public static void refused(WorkshopBoardActions.Outcome outcome) {
        if (Minecraft.getInstance().screen instanceof OrderBoardScreen screen) {
            screen.refused(outcome);
        }
    }

    /**
     * The newest answer to a preview request, with the item and amount it answers. The screen shows it only while the request is the one it shows.
     *
     * @param item      the item the answer is for
     * @param requested the amount the answer is for
     * @param preview   the answer
     */
    public record Answer(ItemStack item, int requested, WorkshopPreview preview) {
    }

    private static Optional<Answer> answer = Optional.empty();

    /**
     * @return the newest answer to a preview request, if one came
     */
    public static Optional<Answer> answer() {
        return answer;
    }

    /**
     * Takes over the server's answer to a preview request, and tells the open board to show it.
     *
     * @param item      the item the answer is for
     * @param requested the amount the answer is for
     * @param preview   the answer
     */
    public static void preview(ItemStack item, int requested, WorkshopPreview preview) {
        answer = Optional.of(new Answer(item, requested, preview));
        if (Minecraft.getInstance().screen instanceof OrderBoardScreen screen) {
            screen.previewChanged();
        }
    }
}
