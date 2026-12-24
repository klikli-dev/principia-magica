// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.client;

import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.List;
import java.util.Optional;

/**
 * The client's copy of the workshop a stylus has selected: its board and its linked parts, as the server last sent them. Empty when the selection is
 * cleared. The parts glow and the line of light runs to the board, but only in the board's dimension, see {@link #board} and {@link #parts}.
 * <p>
 * The copy belongs to the login: it is cleared when the client logs out, so a world or a server never shows the last one's selection.
 */
public final class WorkshopHighlights {

    private static Optional<GlobalPos> board = Optional.empty();
    private static List<BlockPos> parts = List.of();

    private WorkshopHighlights() {
    }

    /**
     * Takes the server's copy. Replaces the previous one.
     */
    public static void receive(Optional<GlobalPos> newBoard, List<BlockPos> newParts) {
        board = newBoard;
        parts = List.copyOf(newParts);
    }

    /**
     * Forgets the copy, as the client logs out.
     */
    public static void clear() {
        receive(Optional.empty(), List.of());
    }

    /**
     * @param current the dimension the player is in
     * @return the board of the selected workshop if it is in the current dimension, empty if none is selected or it is in another dimension
     */
    public static Optional<BlockPos> board(ResourceKey<Level> current) {
        return board.filter(pos -> pos.dimension().equals(current)).map(GlobalPos::pos);
    }

    /**
     * @param current the dimension the player is in
     * @return the parts of the selected workshop, in link order, empty if the board is not in the current dimension
     */
    public static List<BlockPos> parts(ResourceKey<Level> current) {
        return board(current).isPresent() ? parts : List.of();
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }
}
