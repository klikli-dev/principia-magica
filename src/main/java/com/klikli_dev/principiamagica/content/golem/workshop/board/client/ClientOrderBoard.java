// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopTablets;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopPreview;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import org.jspecify.annotations.Nullable;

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
    private static Optional<Integer> requestedTab = Optional.empty();
    private static long requestedTabSince;
    private static PickFeedback.@Nullable Pending pendingPick;
    private static Optional<WorkshopBoardActions.Outcome> deferredPickRefusal = Optional.empty();
    private static @Nullable ResourceKey<Level> deferredRefusalDimension;
    private static long deferredRefusalSince;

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
     * Asks the next order board screen opened shortly after this call to show the given tab (used when reopening after world pick mode).
     */
    public static void requestTab(int tab) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        requestedTab = Optional.of(tab);
        requestedTabSince = level.getGameTime();
    }

    /**
     * @return the pending tab request, if recent enough to belong to this open
     */
    public static Optional<Integer> takeRequestedTab() {
        Optional<Integer> taken = requestedTab;
        requestedTab = Optional.empty();
        Level level = Minecraft.getInstance().level;
        if (taken.isEmpty() || level == null || !PickFeedback.isFresh(level.getGameTime(), requestedTabSince, PICK_TICKS)) {
            return Optional.empty();
        }
        return taken;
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
        if (taken.isEmpty() || level == null || !PickFeedback.isFresh(level.getGameTime(), pickSince, PICK_TICKS)) {
            return Optional.empty();
        }
        return taken;
    }

    /**
     * Records the single world pick awaiting the server's answer. Replaces any previous pending pick.
     */
    public static void expectPickResult(GlobalPos board, WorkshopBoardActions.PlaceKind kind, Optional<BlockPos> container,
                                        boolean expectReopen, Component successSummary) {
        Level level = Minecraft.getInstance().level;
        if (level == null) {
            pendingPick = null;
            return;
        }
        pendingPick = new PickFeedback.Pending(level.dimension(), expectReopen, level.getGameTime(), successSummary, board, kind, container);
        deferredPickRefusal = Optional.empty();
        deferredRefusalDimension = null;
    }

    /**
     * Handles the server's outcome for the pending world pick, playing sound or showing the result only once the server decided.
     * Refusals arriving before the reopened board screen opens are deferred until the screen opens (or shown as overlay if it times out).
     */
    public static void pickResult(WorkshopBoardActions.Outcome outcome) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null) {
            clearPendingPick();
            return;
        }

        boolean boardOpen = minecraft.screen instanceof OrderBoardScreen;
        PickFeedback.Pending pending = pendingPick;
        PickFeedback.Action action = PickFeedback.resolve(pending, outcome, level.dimension(), level.getGameTime(), boardOpen);
        if (action.clearPending()) {
            pendingPick = null;
        }
        if (outcome == WorkshopBoardActions.Outcome.DONE && pending != null && action.playSound()) {
            snapshot = PickFeedback.applyAcceptedPlace(snapshot, snapshotBoard, pending, outcome);
            if (minecraft.screen instanceof OrderBoardScreen screen) {
                screen.snapshotChanged();
            }
        }
        if (action.playSound()) {
            level.playLocalSound(player.getX(), player.getY(), player.getZ(), SoundRegistry.STYLUS_LINK_BOTH.get(),
                    SoundSource.PLAYERS, 1.0F, 1.0F, false);
        }
        action.overlay().ifPresent(player::sendOverlayMessage);
        if (action.boardRefusal().isPresent() && minecraft.screen instanceof OrderBoardScreen screen) {
            screen.refused(action.boardRefusal().get());
        }
        if (action.deferBoardRefusal().isPresent()) {
            deferredPickRefusal = action.deferBoardRefusal();
            deferredRefusalDimension = level.dimension();
            deferredRefusalSince = level.getGameTime();
        }
    }

    /**
     * @return any deferred refusal from a world pick that arrived just before the board reopened
     */
    public static Optional<WorkshopBoardActions.Outcome> takeDeferredPickRefusal() {
        Optional<WorkshopBoardActions.Outcome> taken = deferredPickRefusal;
        deferredPickRefusal = Optional.empty();
        ResourceKey<Level> dim = deferredRefusalDimension;
        deferredRefusalDimension = null;
        Level level = Minecraft.getInstance().level;
        if (taken.isEmpty() || level == null || !level.dimension().equals(dim)
                || level.getGameTime() - deferredRefusalSince > PickFeedback.EXPIRE_TICKS
                || level.getGameTime() < deferredRefusalSince) {
            return Optional.empty();
        }
        return taken;
    }

    /**
     * Clears any pending world pick on logout, dimension change, or expiry.
     */
    public static void tickPickState(ClientLevel level, LocalPlayer player) {
        long now = level.getGameTime();
        if (pendingPick != null && (!pendingPick.dimension().equals(level.dimension()) || pendingPick.expired(now))) {
            pendingPick = null;
        }
        if (deferredPickRefusal.isPresent()) {
            if (!level.dimension().equals(deferredRefusalDimension)) {
                deferredPickRefusal = Optional.empty();
                deferredRefusalDimension = null;
            } else if (now - deferredRefusalSince > PickFeedback.EXPIRE_TICKS || now < deferredRefusalSince) {
                WorkshopBoardActions.Outcome outcome = deferredPickRefusal.get();
                deferredPickRefusal = Optional.empty();
                deferredRefusalDimension = null;
                player.sendOverlayMessage(PickFeedback.refusalComponent(outcome));
            }
        }
    }

    public static void clearPendingPick() {
        pendingPick = null;
        deferredPickRefusal = Optional.empty();
        deferredRefusalDimension = null;
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clearPendingPick();
        requestedTab = Optional.empty();
        pick = Optional.empty();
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
     * Shows the result of moving recipe tablets from crafting golems to tablet shelves on the open board.
     *
     * @param result the move counts and flags
     */
    public static void moveResult(WorkshopTablets.MoveResult result) {
        if (Minecraft.getInstance().screen instanceof OrderBoardScreen screen) {
            screen.showNotice(WorkshopTablets.formatResult(result));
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
