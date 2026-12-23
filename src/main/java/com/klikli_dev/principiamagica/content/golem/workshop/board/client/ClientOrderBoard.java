// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import net.minecraft.client.Minecraft;

import java.util.Optional;

/**
 * The client's copy of the order board: the last snapshot the server sent. The screen reads it, and is rebuilt when it changes. Client side only.
 */
public final class ClientOrderBoard {

    private static Optional<WorkshopSnapshot> snapshot = Optional.empty();

    private ClientOrderBoard() {
    }

    /**
     * @return the last snapshot the server sent, or empty if the board has no workshop
     */
    public static Optional<WorkshopSnapshot> snapshot() {
        return snapshot;
    }

    /**
     * Takes over the snapshot the server has just sent.
     *
     * @param received the new snapshot, or empty
     */
    public static void receive(Optional<WorkshopSnapshot> received) {
        snapshot = received;
        if (Minecraft.getInstance().screen instanceof OrderBoardScreen screen) {
            screen.snapshotChanged();
        }
    }
}
