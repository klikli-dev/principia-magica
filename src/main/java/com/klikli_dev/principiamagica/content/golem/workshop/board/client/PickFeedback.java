// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.Nullable;

import java.util.Locale;
import java.util.Optional;

/**
 * Pure decision logic for what the player sees when the server answers a world pick request ({@code MessageWorkshopPlaceResult}).
 * Keeps only one pending pick at a time, cleared on logout, dimension change, or after {@link #EXPIRE_TICKS}.
 * No client imports, so every branch can be tested directly in gametests.
 */
public final class PickFeedback {

    /**
     * How many client ticks a pending pick (or deferred refusal awaiting board reopen) waits before expiring.
     */
    public static final long EXPIRE_TICKS = 100L;

    /**
     * The single pending world pick awaiting a server answer.
     *
     * @param dimension      the dimension in which the pick was sent
     * @param expectReopen   whether the client asked the server to reopen the board screen
     * @param sentTick       the client game time when the pick was sent
     * @param successSummary the overlay message shown if accepted while the board stays closed
     * @param board          the board this pick updates, or null when only feedback is tested
     * @param kind           whether this pick sets the delivery or pickup chest
     * @param container      the chosen container position, or empty to clear to automatic / same chest
     */
    public record Pending(ResourceKey<Level> dimension, boolean expectReopen, long sentTick, Component successSummary,
                          @Nullable GlobalPos board, WorkshopBoardActions.PlaceKind kind, Optional<BlockPos> container) {
        public Pending(ResourceKey<Level> dimension, boolean expectReopen, long sentTick, Component successSummary) {
            this(dimension, expectReopen, sentTick, successSummary, null, WorkshopBoardActions.PlaceKind.DELIVERY, Optional.empty());
        }

        public boolean expired(long now) {
            return now < this.sentTick || now - this.sentTick > EXPIRE_TICKS;
        }
    }

    /**
     * What the client should do with a received server outcome.
     *
     * @param playSound          whether to play the stylus link sound
     * @param overlay            overlay message above the hotbar, if any
     * @param boardRefusal       refusal to show immediately on an open order board screen
     * @param deferBoardRefusal  refusal to hold until the reopened board screen opens (falling back to overlay on expiry)
     * @param clearPending       whether to clear the pending pick
     */
    public record Action(boolean playSound, Optional<Component> overlay, Optional<WorkshopBoardActions.Outcome> boardRefusal,
                         Optional<WorkshopBoardActions.Outcome> deferBoardRefusal, boolean clearPending) {
        public static final Action NONE = new Action(false, Optional.empty(), Optional.empty(), Optional.empty(), true);
    }

    private PickFeedback() {
    }

    /**
     * @return whether a client timestamped request made at {@code since} is still fresh at {@code now},
     * rejecting both expired requests and timestamps in the future (e.g. from a previous world with a larger game time)
     */
    public static boolean isFresh(long now, long since, long maxAge) {
        return now >= since && now - since <= maxAge;
    }

    /**
     * Decides what the player gets to see for a server answer to a world pick.
     *
     * @param pending          the pending pick, or null if none is waiting
     * @param outcome          the outcome returned by the server
     * @param currentDimension the player's current dimension
     * @param now              the current client game time
     * @param boardOpen        whether an {@code OrderBoardScreen} is currently open
     * @return the feedback actions to perform
     */
    public static Action resolve(@Nullable Pending pending, WorkshopBoardActions.Outcome outcome,
                                 ResourceKey<Level> currentDimension, long now, boolean boardOpen) {
        if (pending == null || !pending.dimension().equals(currentDimension) || pending.expired(now)) {
            return Action.NONE;
        }

        if (outcome == WorkshopBoardActions.Outcome.DONE || outcome == WorkshopBoardActions.Outcome.NONE) {
            boolean showOverlay = !pending.expectReopen() && !boardOpen;
            return new Action(outcome == WorkshopBoardActions.Outcome.DONE,
                    showOverlay ? Optional.of(pending.successSummary()) : Optional.empty(),
                    Optional.empty(), Optional.empty(), true);
        }

        if (boardOpen) {
            return new Action(false, Optional.empty(), Optional.of(outcome), Optional.empty(), true);
        }

        if (pending.expectReopen()) {
            return new Action(false, Optional.empty(), Optional.empty(), Optional.of(outcome), true);
        }

        return new Action(false, Optional.of(refusalComponent(outcome)), Optional.empty(), Optional.empty(), true);
    }

    /**
     * Applies an accepted world-pick place to the client's cached snapshot when the outcome is {@link WorkshopBoardActions.Outcome#DONE}
     * and the snapshot belongs to the same board as the pending pick. Otherwise returns the snapshot unchanged.
     */
    public static Optional<WorkshopSnapshot> applyAcceptedPlace(Optional<WorkshopSnapshot> current,
                                                                Optional<GlobalPos> snapshotBoard,
                                                                @Nullable Pending pending,
                                                                WorkshopBoardActions.Outcome outcome) {
        if (current.isEmpty() || pending == null || outcome != WorkshopBoardActions.Outcome.DONE
                || pending.board() == null || !snapshotBoard.equals(Optional.of(pending.board()))) {
            return current;
        }
        WorkshopSnapshot snap = current.get();
        WorkshopSnapshot.Settings old = snap.settings();
        WorkshopSnapshot.Settings updated = pending.kind() == WorkshopBoardActions.PlaceKind.PICKUP
                ? new WorkshopSnapshot.Settings(old.delivery(), old.ordersFirst(), old.favourites(), pending.container())
                : new WorkshopSnapshot.Settings(pending.container(), old.ordersFirst(), old.favourites(), old.pickup());
        return Optional.of(new WorkshopSnapshot(updated, snap.info(), snap.active(), snap.craftables(),
                snap.craftablesCut(), snap.unreachable(), snap.standing()));
    }

    /**
     * @return the existing translated refusal text for the outcome
     */
    public static Component refusalComponent(WorkshopBoardActions.Outcome outcome) {
        return Component.translatable("gui.principiamagica.workshop.board.refused." + outcome.name().toLowerCase(Locale.ROOT));
    }
}
