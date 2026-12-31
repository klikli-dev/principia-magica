// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageWorkshopHighlights;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The workshop a stylus has selected on a board. A stylus click on a board with no golem selected selects the board's workshop, and a second click
 * clears it. The selection is kept on the stylus, so it survives a save.
 * <p>
 * The parts of the selected workshop glow, and the line of light runs to the board. The client shows the glow only while a stylus with the selection
 * is in a hand, and only in the board's dimension. The server keeps, per player, the workshop it last told the client about ({@link #SHOWN}), and
 * {@link #onPlayerTick} sends a new highlight or a clear only when the hands' selection changed: a stylus that comes into a hand later, or a switch
 * between two styluses, is shown at once, and nothing is sent on the ticks in between. {@link #sync} sends a change of a workshop to everyone it is
 * shown to, in any dimension.
 */
public final class WorkshopSelection {

    private static final MessageWorkshopHighlights CLEAR = new MessageWorkshopHighlights(
            Optional.empty(), List.of(), List.of(), Optional.empty(), Optional.empty(), List.of(), List.of());

    /**
     * The workshop each player's client was last told about, by player id. A player is absent while the client shows no selection. Only touched on
     * the server thread.
     */
    private static final Map<UUID, UUID> SHOWN = new HashMap<>();

    private WorkshopSelection() {
    }

    /**
     * @return whether the player is allowed to select and see highlights for the workshop: its owner, or anyone while it has no owner yet
     */
    public static boolean canSelect(ServerPlayer player, Workshop workshop) {
        return workshop.owner().isEmpty() || workshop.owner().get().equals(player.getUUID());
    }

    /**
     * Selects the workshop of the board on the stylus, or clears the selection if the stylus already has that workshop selected. Does nothing if
     * the board has no workshop or the player is not allowed to select it.
     *
     * @return the selected workshop, empty if the selection was cleared, refused, or the board has no workshop
     */
    public static Optional<UUID> toggle(ServerLevel level, ServerPlayer player, ItemStack stylus, BlockPos board) {
        Optional<Workshop> workshop = WorkshopBoards.at(level, board);
        if (workshop.isEmpty() || !canSelect(player, workshop.get())) {
            return Optional.empty();
        }

        UUID id = workshop.get().id();
        if (id.equals(stylus.get(DataComponentRegistry.STYLUS_WORKSHOP.get()))) {
            stylus.remove(DataComponentRegistry.STYLUS_WORKSHOP.get());
            SHOWN.remove(player.getUUID());
            Networking.sendTo(player, CLEAR);
            return Optional.empty();
        }

        stylus.remove(DataComponentRegistry.STYLUS_OPTIC.get());
        stylus.set(DataComponentRegistry.STYLUS_WORKSHOP.get(), id);
        SHOWN.put(player.getUUID(), id);
        Networking.sendTo(player, highlight(workshop.get()));
        return Optional.of(id);
    }

    /**
     * Called every server tick for each player. Sends the player the selection of the stylus in a hand if it changed since the last send, see
     * {@link #refresh}.
     */
    public static void onPlayerTick(ServerPlayer player) {
        if (player.level() instanceof ServerLevel level) {
            refresh(level, player).ifPresent(message -> Networking.sendTo(player, message));
        }
    }

    /**
     * Forgets what the player's client was told. Called when the player logs out, so the next login is told afresh.
     */
    public static void forget(UUID player) {
        SHOWN.remove(player);
    }

    public static void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        forget(event.getEntity().getUUID());
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        SHOWN.clear();
    }

    /**
     * Compares the selection of the stylus in the player's hands with the one the client was last told about.
     *
     * @return the message to send now, empty if the client already has the right selection
     */
    public static Optional<MessageWorkshopHighlights> refresh(ServerLevel level, ServerPlayer player) {
        UUID held = heldWorkshop(level, player).orElse(null);
        UUID shown = SHOWN.get(player.getUUID());
        if (Objects.equals(held, shown)) {
            return Optional.empty();
        }

        if (held == null) {
            SHOWN.remove(player.getUUID());
            return Optional.of(CLEAR);
        }

        SHOWN.put(player.getUUID(), held);
        return Optional.of(current(level, held));
    }

    /**
     * Sends the workshop's board and parts to everyone it is shown to and who may select it, on any level of the server, or the clear if the
     * workshop is gone or the player is no longer allowed to select it. Call it after every change to the workshop's board, parts, links, settings
     * or membership, and when it is removed.
     */
    public static void sync(ServerLevel level, UUID workshop) {
        Optional<Workshop> found = Workshops.of(level).get(workshop);
        MessageWorkshopHighlights message = found.map(WorkshopSelection::highlight).orElse(CLEAR);
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (!workshop.equals(SHOWN.get(player.getUUID()))) {
                continue;
            }
            if (found.isEmpty() || !canSelect(player, found.get())) {
                SHOWN.remove(player.getUUID());
                Networking.sendTo(player, CLEAR);
            } else {
                Networking.sendTo(player, message);
            }
        }
    }

    /**
     * @return the message that shows the workshop as it is now: its board and parts, or the clear if the workshop is gone
     */
    public static MessageWorkshopHighlights current(ServerLevel level, UUID workshop) {
        return Workshops.of(level).get(workshop).map(WorkshopSelection::highlight).orElse(CLEAR);
    }

    /**
     * @return true if the player holds a stylus with the workshop selected in the main hand or the off hand. A stylus elsewhere in the inventory does
     * not count: the client shows the parts only for a stylus held in a hand (WorkplaceTargeting.heldStylus).
     */
    public static boolean holds(ServerPlayer player, UUID workshop) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (player.getItemInHand(hand).getItem() instanceof StylusItem && workshop.equals(player.getItemInHand(hand).get(DataComponentRegistry.STYLUS_WORKSHOP.get()))) {
                return true;
            }
        }
        return false;
    }

    /**
     * The workshop the holder's stylus shows: when a golem is selected on the stylus, that golem wins (its board's workshop if it belongs to one
     * and the player owns it, else none, never a stale board selection on the same stylus); otherwise the workshop the stylus has selected, if the
     * player may select it. The main hand comes first, then the off hand.
     *
     * @return the workshop shown for the holder, empty if the holder holds no stylus with an allowed golem in a workshop or workshop selected
     */
    public static Optional<UUID> heldWorkshop(ServerLevel level, ServerPlayer player) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack stack = player.getItemInHand(hand);
            if (stack.getItem() instanceof StylusItem) {
                if (stack.get(DataComponentRegistry.STYLUS_SELECTION.get()) != null) {
                    return StylusItem.findSelectedGolem(player, stack)
                            .filter(golem -> player.getUUID().equals(golem.getOwnerUUID()))
                            .flatMap(golem -> WorkshopBoards.boardWorkshopOf(level, golem))
                            .filter(workshop -> canSelect(player, workshop))
                            .map(Workshop::id);
                }

                UUID workshopId = stack.get(DataComponentRegistry.STYLUS_WORKSHOP.get());
                if (workshopId != null) {
                    return Workshops.of(level).get(workshopId)
                            .filter(workshop -> canSelect(player, workshop))
                            .map(Workshop::id);
                }
            }
        }
        return Optional.empty();
    }

    /**
     * The same check as {@link #holds} for any workshop, on the hands' items: a stylus with a workshop selected, or with a golem selected (its
     * workshop is shown then, see {@link #heldWorkshop}), in the main hand or the off hand. The client uses it to draw the glow, so the glow stops at
     * once when the stylus leaves the hands, not at the next sync.
     *
     * @return true if one of the two hands holds a stylus with a workshop or a golem selected
     */
    public static boolean holdsSelectedInHands(ItemStack mainHand, ItemStack offHand) {
        for (ItemStack stack : new ItemStack[]{mainHand, offHand}) {
            if (stack.getItem() instanceof StylusItem
                    && (stack.get(DataComponentRegistry.STYLUS_WORKSHOP.get()) != null || stack.get(DataComponentRegistry.STYLUS_SELECTION.get()) != null)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return the message that shows the workshop's board and parts
     */
    public static MessageWorkshopHighlights highlight(Workshop workshop) {
        Optional<GlobalPos> board = workshop.board();
        List<BlockPos> parts = workshop.parts().stream().map(WorkshopPart::pos).toList();
        List<MessageWorkshopHighlights.Face> faces = new ArrayList<>();
        for (WorkshopPart part : workshop.parts()) {
            part.machine().ifPresent(machine -> {
                for (Direction side : Direction.values()) {
                    faces.add(new MessageWorkshopHighlights.Face(part.pos(), side, machine.sideOf(side)));
                }
            });
        }
        return new MessageWorkshopHighlights(board, parts, faces, workshop.settings().delivery(), workshop.settings().pickup(),
                workshop.links(), workshop.members());
    }
}
