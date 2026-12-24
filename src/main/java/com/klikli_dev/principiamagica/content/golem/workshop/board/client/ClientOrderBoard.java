// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import net.minecraft.client.Minecraft;

import java.util.Optional;

/**
 * The client's copy of the order board: the last snapshot the server sent, and whether this player owns the workshop. The screen reads it, and is
 * rebuilt when it changes. Client side only.
 */
public final class ClientOrderBoard {

    private static Optional<WorkshopSnapshot> snapshot = Optional.empty();
    private static boolean owner;

    private ClientOrderBoard() {
    }

    /**
     * @return the last snapshot the server sent, or empty if the board has no workshop
     */
    public static Optional<WorkshopSnapshot> snapshot() {
        return snapshot;
    }

    /**
     * @return whether this player owns the workshop, which decides whether the screen lets the player change its settings
     */
    public static boolean owner() {
        return owner;
    }

    /**
     * Takes over the snapshot the server has just sent.
     *
     * @param received the new snapshot, or empty
     * @param isOwner  whether this player owns the workshop
     */
    public static void receive(Optional<WorkshopSnapshot> received, boolean isOwner) {
        snapshot = received;
        owner = isOwner;
        if (Minecraft.getInstance().screen instanceof OrderBoardScreen screen) {
            screen.snapshotChanged();
        }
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
}
