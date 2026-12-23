// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.client;

import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.Optional;

/**
 * The client's copy of the workshop a stylus has selected: its board and its linked parts, as the server last sent them. Empty when the selection is
 * cleared. The parts glow and the line of light runs to the board, see {@link #board} and {@link #parts}.
 */
public final class WorkshopHighlights {

    private static Optional<BlockPos> board = Optional.empty();
    private static List<BlockPos> parts = List.of();

    private WorkshopHighlights() {
    }

    /**
     * Takes the server's copy. Replaces the previous one.
     */
    public static void receive(Optional<BlockPos> newBoard, List<BlockPos> newParts) {
        board = newBoard;
        parts = List.copyOf(newParts);
    }

    /**
     * @return the board of the selected workshop, empty if none is selected
     */
    public static Optional<BlockPos> board() {
        return board;
    }

    /**
     * @return the parts of the selected workshop, in link order
     */
    public static List<BlockPos> parts() {
        return parts;
    }
}
