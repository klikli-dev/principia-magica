// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopHighlights;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The workshop a stylus has selected on a board. A stylus click on a board with no golem selected selects the board's workshop, and a second click
 * clears it. The selection is kept on the stylus, so it survives a save.
 * <p>
 * The parts of the selected workshop glow, and the line of light runs to the board. The server sends the board and the parts only to players who hold
 * a stylus with that workshop selected: {@link #holders} lists them. A change to the workshop, its parts or its board is sent to them at once, and a
 * workshop that is gone clears the selection of its holders.
 */
public final class WorkshopSelection {

    private static final MessageWorkshopHighlights CLEAR = new MessageWorkshopHighlights(Optional.empty(), List.of());

    private WorkshopSelection() {
    }

    /**
     * Selects the workshop of the board on the stylus, or clears the selection if the stylus already has that workshop selected. Does nothing if
     * the board has no workshop.
     *
     * @return the selected workshop, empty if the selection was cleared or the board has no workshop
     */
    public static Optional<UUID> toggle(ServerLevel level, ServerPlayer player, ItemStack stylus, BlockPos board) {
        Optional<Workshop> workshop = WorkshopBoards.at(level, board);
        if (workshop.isEmpty()) {
            return Optional.empty();
        }

        UUID id = workshop.get().id();
        if (id.equals(stylus.get(DataComponentRegistry.STYLUS_WORKSHOP.get()))) {
            stylus.remove(DataComponentRegistry.STYLUS_WORKSHOP.get());
            Networking.sendTo(player, CLEAR);
            return Optional.empty();
        }

        stylus.set(DataComponentRegistry.STYLUS_WORKSHOP.get(), id);
        Networking.sendTo(player, highlight(workshop.get()));
        return Optional.of(id);
    }

    /**
     * Sends the workshop's board and parts to its holders, or clears the selection of the holders if the workshop is gone. Call it after every change
     * to the workshop's board or parts.
     */
    public static void sync(ServerLevel level, UUID workshop) {
        Optional<Workshop> found = Workshops.of(level).get(workshop);
        for (ServerPlayer holder : holders(level, workshop)) {
            Networking.sendTo(holder, found.map(WorkshopSelection::highlight).orElse(CLEAR));
        }
    }

    /**
     * @return the players of the level who hold a stylus with the workshop selected
     */
    public static List<ServerPlayer> holders(ServerLevel level, UUID workshop) {
        return level.players().stream().filter(player -> holds(player, workshop)).toList();
    }

    /**
     * @return true if the player holds a stylus with the workshop selected in the main hand or the off hand. A stylus elsewhere in the inventory does
     * not count: the client shows the parts only for a stylus held in a hand (WorkplaceTargeting.heldStylus).
     */
    public static boolean holds(ServerPlayer player, UUID workshop) {
        for (ItemStack stack : new ItemStack[]{player.getMainHandItem(), player.getOffhandItem()}) {
            if (stack.getItem() instanceof StylusItem && workshop.equals(stack.get(DataComponentRegistry.STYLUS_WORKSHOP.get()))) {
                return true;
            }
        }
        return false;
    }

    /**
     * The same check as {@link #holds} for any workshop, on the hands' items: a stylus with a workshop selected in the main hand or the off hand. The
     * client uses it to draw the glow, so the glow stops at once when the stylus leaves the hands, not at the next sync.
     *
     * @return true if one of the two hands holds a stylus with a workshop selected
     */
    public static boolean holdsSelectedInHands(ItemStack mainHand, ItemStack offHand) {
        for (ItemStack stack : new ItemStack[]{mainHand, offHand}) {
            if (stack.getItem() instanceof StylusItem && stack.get(DataComponentRegistry.STYLUS_WORKSHOP.get()) != null) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return the message that shows the workshop's board and parts
     */
    public static MessageWorkshopHighlights highlight(Workshop workshop) {
        Optional<BlockPos> board = workshop.board().map(GlobalPos::pos);
        List<BlockPos> parts = workshop.parts().stream().map(WorkshopPart::pos).toList();
        return new MessageWorkshopHighlights(board, parts);
    }
}
