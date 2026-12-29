// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.client;

import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopHighlights;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The client's copy of the workshop a stylus has selected: its board, its linked parts and the role of each face of its marked machines, as the server
 * last sent them. Empty when the selection is cleared. The parts glow and the line of light runs to the board, and the faces show their roles, but only
 * in the board's dimension, see {@link #board} and {@link #parts}.
 * <p>
 * The copy belongs to the login: it is cleared when the client logs out, so a world or a server never shows the last one's selection.
 */
public final class WorkshopHighlights {

    private static Optional<GlobalPos> board = Optional.empty();
    private static List<BlockPos> parts = List.of();
    private static List<MessageWorkshopHighlights.Face> faces = List.of();
    private static Optional<BlockPos> delivery = Optional.empty();
    private static Optional<BlockPos> pickup = Optional.empty();
    private static List<ContainerLink> links = List.of();
    private static List<UUID> members = List.of();
    private static Set<UUID> memberSet = Set.of();

    private WorkshopHighlights() {
    }

    /**
     * Takes the server's copy. Replaces the previous one.
     */
    public static void receive(Optional<GlobalPos> newBoard, List<BlockPos> newParts, List<MessageWorkshopHighlights.Face> newFaces,
                               Optional<BlockPos> newDelivery, Optional<BlockPos> newPickup, List<ContainerLink> newLinks,
                               List<UUID> newMembers) {
        board = newBoard;
        parts = List.copyOf(newParts);
        faces = List.copyOf(newFaces);
        delivery = newDelivery;
        pickup = newPickup;
        links = List.copyOf(newLinks);
        members = List.copyOf(newMembers);
        memberSet = members.isEmpty() ? Set.of() : Set.copyOf(members);
    }

    /**
     * Forgets the copy, as the client logs out.
     */
    public static void clear() {
        receive(Optional.empty(), List.of(), List.of(), Optional.empty(), Optional.empty(), List.of(), List.of());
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

    /**
     * @param current the dimension the player is in
     * @return the faces of the marked machines of the selected workshop, empty if the board is not in the current dimension
     */
    public static List<MessageWorkshopHighlights.Face> faces(ResourceKey<Level> current) {
        return board(current).isPresent() ? faces : List.of();
    }

    /**
     * @param current the dimension the player is in
     * @param machine the position of a part
     * @param side    the face of the part's block
     * @return the role of the face if the part is a marked machine of the selected workshop, empty otherwise
     */
    public static Optional<MachineSide> role(ResourceKey<Level> current, BlockPos machine, Direction side) {
        return faces(current).stream()
                .filter(face -> face.machine().equals(machine) && face.side() == side)
                .map(MessageWorkshopHighlights.Face::role)
                .findFirst();
    }

    /**
     * @param current the dimension the player is in
     * @return the delivery chest of the selected workshop if it is in the current dimension, empty if automatic or in another dimension
     */
    public static Optional<BlockPos> delivery(ResourceKey<Level> current) {
        return board(current).isPresent() ? delivery : Optional.empty();
    }

    /**
     * @param current the dimension the player is in
     * @return the pickup chest of the selected workshop if it is in the current dimension, empty if same as delivery or in another dimension
     */
    public static Optional<BlockPos> pickup(ResourceKey<Level> current) {
        return board(current).isPresent() ? pickup : Optional.empty();
    }

    /**
     * @param current the dimension the player is in
     * @return the container links owned by the selected workshop, empty if the board is not in the current dimension
     */
    public static List<ContainerLink> links(ResourceKey<Level> current) {
        return board(current).isPresent() ? links : List.of();
    }

    /**
     * @param current the dimension the player is in
     * @return the crafting golem ids that belong to the selected workshop, empty if the board is not in the current dimension
     */
    public static List<UUID> members(ResourceKey<Level> current) {
        return board(current).isPresent() ? members : List.of();
    }

    /**
     * @param current the dimension the player is in
     * @return set of member golem ids for fast membership checks without per-frame allocation
     */
    public static Set<UUID> memberSet(ResourceKey<Level> current) {
        return board(current).isPresent() ? memberSet : Set.of();
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        clear();
    }
}
