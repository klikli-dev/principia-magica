// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecord;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecords;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.StandingOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopDelivery;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSelection;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;

/**
 * The server side of the order board's actions. Each action is checked here before anything changes: the board must be in reach of the player, the
 * board's workshop must exist, and the action must be one the player may take. Anyone who can use the board may order, cancel and pin favourites;
 * only the workshop's owner may change its delivery place and its priority. Stale ids, unlinked containers and changed standing orders are refused,
 * and nothing changes then.
 */
public final class WorkshopBoardActions {

    /**
     * How far a player may stand from a board to use it, squared. The same reach as a clay seal's settings.
     */
    public static final double MAX_DISTANCE_SQR = 8.0 * 8.0;

    /**
     * The outcome of an action.
     */
    public enum Outcome {
        /** The action was done. */
        DONE,
        /** The action was NONE, or it does nothing. Nothing changed. */
        NONE,
        /** The player is not at the board, or the board is gone. Nothing changed. */
        NO_BOARD,
        /** The board has no workshop, so there is nothing to change. */
        NO_WORKSHOP,
        /** Only the workshop's owner may do this. Nothing changed. */
        NOT_OWNER,
        /** The order, or the standing order, is not there any more. Nothing changed. */
        NOT_FOUND,
        /** The player may not interact with the seal of the standing order, as for a click on it. Nothing changed. */
        NOT_ALLOWED,
        /** The action's values are not valid, for example an item that is no craftable of the workshop. Nothing changed. */
        REFUSED,
        /** No tablet of the workshop makes the item. Nothing changed. */
        NO_RECIPE,
        /** The workshop is asleep and does not know yet what it makes: go near it, then order. Nothing changed. */
        ASLEEP,
        /** The workshop keeps as many orders as it can. Nothing changed. */
        FULL,
        /** The container is not a linked container of the workshop. Nothing changed. */
        BAD_TARGET,
        /** The standing order changed since the player saw it. Nothing changed. */
        CHANGED,
        /** The standing order's seal is not loaded or not there now. Nothing changed. */
        UNLOADED,
        /** The player carries no portable order board bound to this board. Nothing changed. */
        NOT_CARRIED,
        /** The player is in another dimension than the board the portable board is bound to. Nothing changed. */
        OTHER_DIMENSION,
        /** The inventory has no room for any item of the record, which stays where it is. Nothing changed. */
        NO_ROOM,
        /** The record belongs to another player, and the player is not the workshop's owner. Nothing changed. */
        NOT_YOURS,
        /** A spectator may not take a record. */
        SPECTATOR
    }

    private WorkshopBoardActions() {
    }

    /**
     * @return whether the player may use the board now: the board is an order board of the player's level, and the player is within reach of it
     */
    public static boolean inReach(ServerPlayer player, BlockPos board) {
        return player.level().getBlockEntity(board) instanceof OrderBoardBlockEntity
                && player.distanceToSqr(Vec3.atCenterOf(board)) <= MAX_DISTANCE_SQR;
    }

    /**
     * Applies an action of the player at the board. Validates the board and the action, then changes the workshop, or changes nothing.
     *
     * @param player the player who asks
     * @param board  the position of the board the player uses
     * @param action the action
     * @return the outcome
     */
    public static Outcome apply(ServerPlayer player, BlockPos board, WorkshopAction action) {
        return apply(player, BoardAccess.atBoard(board), action);
    }

    /**
     * Applies an action of the player through the access they have to the board, see {@link BoardAccess}. The access is checked first, on every
     * action, so a player who stopped carrying the bound item, or went to another dimension, changes nothing.
     *
     * @param player the player who asks
     * @param access how the player reaches the board
     * @param action the action
     * @return the outcome
     */
    public static Outcome apply(ServerPlayer player, BoardAccess access, WorkshopAction action) {
        if (action.kind() == WorkshopAction.Kind.NONE) {
            return Outcome.NONE;
        }

        Optional<Outcome> refused = access.refusal(player);
        if (refused.isPresent()) {
            return refused.get();
        }

        ServerLevel level = (ServerLevel) player.level();
        Optional<Workshop> found = access.workshop(level);
        if (found.isEmpty()) {
            return Outcome.NO_WORKSHOP;
        }

        Workshop workshop = found.get();
        if (needsLoadedBlock(action.kind()) && action.pos().filter(pos -> !level.hasChunkAt(pos)).isPresent()) {
            // A machine or a seal is changed through its block, which is not loaded: it is refused until it loads. Orders and settings go on.
            return Outcome.UNLOADED;
        }

        return switch (action.kind()) {
            case NONE -> Outcome.NONE;
            case PLACE_ORDER -> place(player, level, workshop, action);
            case CANCEL_ORDER -> cancel(level, workshop, action);
            case MOVE_TOP -> moveToTop(level, workshop, action);
            case SET_FAVOURITE -> favourite(level, workshop, action);
            case SET_DELIVERY -> delivery(player, level, workshop, action);
            case SET_ORDERS_FIRST -> ordersFirst(player, level, workshop, action);
            case SET_STANDING_AMOUNT -> standing(player, level, workshop, action);
            case SET_MACHINE_FUEL -> machineFuel(player, level, workshop, action);
            case SET_MACHINE_SIDE -> machineSide(player, level, workshop, action);
            case CLEAR_MACHINE -> clearMachine(player, level, workshop, action);
            case SET_PICKUP -> pickup(player, level, workshop, action);
            case TAKE_RECORD -> takeRecord(player, level, action);
        };
    }

    /**
     * @return whether the action changes a machine or a seal through its block, so the block must be loaded for it
     */
    private static boolean needsLoadedBlock(WorkshopAction.Kind kind) {
        return switch (kind) {
            case CLEAR_MACHINE, SET_MACHINE_FUEL, SET_MACHINE_SIDE, SET_STANDING_AMOUNT -> true;
            default -> false;
        };
    }

    /**
     * Clears the batch of a machine of the workshop, for the player who may cancel an order at the board (the same reach, and no owner): the batch
     * ends, its inputs and owed results go to the player. Nothing changes if no batch of this workshop runs at the machine.
     */
    private static Outcome clearMachine(ServerPlayer player, ServerLevel level, Workshop workshop, WorkshopAction action) {
        if (action.pos().isEmpty()) {
            return Outcome.NOT_FOUND;
        }

        BlockPos machine = action.pos().get();
        boolean ours = Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), machine))
                .filter(batch -> batch.workshop().equals(workshop.id())).isPresent();
        if (!ours) {
            return Outcome.NOT_FOUND;
        }

        MachineBatches.clear(level, machine, player);
        return Outcome.DONE;
    }

    private static Outcome place(ServerPlayer player, ServerLevel level, Workshop workshop, WorkshopAction action) {
        if (action.item().isEmpty() || action.amount() < 1) {
            return Outcome.REFUSED;
        }

        WorkshopOrders.PlaceResult result = action.flag()
                ? WorkshopOrders.placeToPlayer(level, workshop.id(), action.item(), action.amount(), player.getUUID()).result()
                : WorkshopOrders.place(level, workshop.id(), action.item(), action.amount(), action.pos(), Optional.of(player.getUUID())).result();
        return switch (result) {
            case PLACED -> Outcome.DONE;
            case NO_WORKSHOP -> Outcome.NO_WORKSHOP;
            case FULL -> Outcome.FULL;
            case NO_RECIPE -> Outcome.NO_RECIPE;
            case ASLEEP -> Outcome.ASLEEP;
            case BAD_TARGET -> Outcome.BAD_TARGET;
        };
    }

    private static Outcome cancel(ServerLevel level, Workshop workshop, WorkshopAction action) {
        Optional<Order> open = openOrder(workshop, action);
        if (open.isEmpty()) {
            return Outcome.NOT_FOUND;
        }

        WorkshopOrders.cancel(level, workshop.id(), open.get().id());
        return Outcome.DONE;
    }

    private static Outcome moveToTop(ServerLevel level, Workshop workshop, WorkshopAction action) {
        Optional<Order> open = openOrder(workshop, action);
        if (open.isEmpty()) {
            return Outcome.NOT_FOUND;
        }

        WorkshopOrders.moveToTop(level, workshop.id(), open.get().id());
        return Outcome.DONE;
    }

    /**
     * Pins or unpins a favourite. Unpinning always works; pinning needs an item the workshop makes, so the list holds only what can be ordered.
     */
    private static Outcome favourite(ServerLevel level, Workshop workshop, WorkshopAction action) {
        if (action.item().isEmpty()) {
            return Outcome.REFUSED;
        }

        if (action.flag() && CraftableCounts.results(level, workshop).stream()
                .noneMatch(result -> ItemStack.isSameItemSameComponents(result, action.item().copyWithCount(1)))) {
            return Outcome.REFUSED;
        }

        Workshops.of(level).update(workshop.id(), current -> current.withSettings(current.settings().withFavourite(action.item(), action.flag())));
        return Outcome.DONE;
    }

    /**
     * Sets the pickup chest: a linked container of the workshop, or the delivery place when the action names none. Only the workshop's owner may.
     */
    private static Outcome pickup(ServerPlayer player, ServerLevel level, Workshop workshop, WorkshopAction action) {
        if (!isOwner(player, workshop)) {
            return Outcome.NOT_OWNER;
        }

        if (!WorkshopDelivery.valid(level, workshop, action.pos())) {
            return Outcome.BAD_TARGET;
        }

        Workshops.of(level).update(workshop.id(), current -> current.withSettings(current.settings().withPickup(action.pos())));
        return Outcome.DONE;
    }

    /**
     * Takes a waiting record into the player's inventory, as far as it fits. Only a record that waits for pickup can be taken, and only by the
     * record's player or the owner of its workshop.
     */
    private static Outcome takeRecord(ServerPlayer player, ServerLevel level, WorkshopAction action) {
        if (action.order().isEmpty()) {
            return Outcome.NOT_FOUND;
        }

        UUID record = action.order().get();
        Optional<DeliveryRecord> found = Workshops.of(level).record(record);
        if (found.isEmpty() || found.get().stage() != DeliveryRecord.Stage.WAITING_PICKUP) {
            return Outcome.NOT_FOUND;
        }

        return switch (DeliveryRecords.handOver(level, player, record)) {
            case GIVEN_ALL, GIVEN_PART -> Outcome.DONE;
            case NOTHING_FITS -> Outcome.NO_ROOM;
            case NOT_YOURS -> Outcome.NOT_YOURS;
            case UNAVAILABLE -> Outcome.SPECTATOR;
            case GONE -> Outcome.NOT_FOUND;
        };
    }

    private static Outcome delivery(ServerPlayer player, ServerLevel level, Workshop workshop, WorkshopAction action) {
        if (!isOwner(player, workshop)) {
            return Outcome.NOT_OWNER;
        }

        if (!WorkshopDelivery.valid(level, workshop, action.pos())) {
            return Outcome.BAD_TARGET;
        }

        Workshops.of(level).update(workshop.id(), current -> current.withSettings(current.settings().withDelivery(action.pos())));
        return Outcome.DONE;
    }

    /**
     * Sets the fuel target of a marked machine: the item is the fuel, which the level's fuel values must accept, and the amount is its target, one to
     * {@link Machine.Fuel#MAX_AMOUNT}. Zero removes the target. Only the workshop's owner may.
     */
    private static Outcome machineFuel(ServerPlayer player, ServerLevel level, Workshop workshop, WorkshopAction action) {
        if (!isOwner(player, workshop)) {
            return Outcome.NOT_OWNER;
        }

        Optional<BlockPos> machine = machineOf(workshop, action);
        if (machine.isEmpty()) {
            return Outcome.NOT_FOUND;
        }

        Optional<Machine.Fuel> target;
        if (action.amount() == 0) {
            target = Optional.empty();
        } else {
            if (action.amount() < 0 || action.amount() > Machine.Fuel.MAX_AMOUNT || action.item().isEmpty()
                    || !level.fuelValues().isFuel(action.item())) {
                return Outcome.REFUSED;
            }
            target = Optional.of(new Machine.Fuel(BuiltInRegistries.ITEM.getKey(action.item().getItem()), action.amount()));
        }

        Optional<Machine.Fuel> fuel = target;
        Workshops.of(level).update(workshop.id(), current -> withMachine(current, machine.get(), found -> found.withFuel(fuel)));
        return Outcome.DONE;
    }

    /**
     * Sets the role of one side of a marked machine. The index is the side's ordinal and the amount the role's ordinal; anything else is refused. Only
     * the workshop's owner may.
     */
    private static Outcome machineSide(ServerPlayer player, ServerLevel level, Workshop workshop, WorkshopAction action) {
        if (!isOwner(player, workshop)) {
            return Outcome.NOT_OWNER;
        }

        Optional<BlockPos> machine = machineOf(workshop, action);
        if (machine.isEmpty()) {
            return Outcome.NOT_FOUND;
        }

        Direction[] sides = Direction.values();
        MachineSide[] roles = MachineSide.values();
        if (action.index() < 0 || action.index() >= sides.length || action.amount() < 0 || action.amount() >= roles.length) {
            return Outcome.REFUSED;
        }

        return setSide(player, level, workshop, machine.get(), sides[action.index()], roles[action.amount()]);
    }

    /**
     * Sets the role of one face of a marked machine of the workshop, and sends the workshop's copy to the holders of its stylus, so the faces show the
     * new role. Only the workshop's owner may, from the board or with a stylus, and nothing changes for a position that is not a marked machine of the
     * workshop.
     *
     * @return the outcome: {@link Outcome#DONE}, {@link Outcome#NOT_OWNER}, or {@link Outcome#NOT_FOUND} for a position that is no marked machine
     */
    public static Outcome setSide(ServerPlayer player, ServerLevel level, Workshop workshop, BlockPos machine, Direction side, MachineSide role) {
        if (!isOwner(player, workshop)) {
            return Outcome.NOT_OWNER;
        }
        if (workshop.partAt(machine).flatMap(WorkshopPart::machine).isEmpty()) {
            return Outcome.NOT_FOUND;
        }

        Workshops.of(level).update(workshop.id(), current -> withMachine(current, machine, found -> {
            Map<Direction, MachineSide> sidesOf = new EnumMap<>(Direction.class);
            sidesOf.putAll(found.sides());
            sidesOf.put(side, role);
            return found.withSides(Map.copyOf(sidesOf));
        }));
        WorkshopSelection.sync(level, workshop.id());
        return Outcome.DONE;
    }

    /**
     * @return the position of the marked machine the action names, empty if the action names no machine of the workshop
     */
    private static Optional<BlockPos> machineOf(Workshop workshop, WorkshopAction action) {
        return action.pos().filter(pos -> workshop.partAt(pos).flatMap(WorkshopPart::machine).isPresent());
    }

    /**
     * @return the workshop with the machine at the position changed by the function, every other part unchanged
     */
    private static Workshop withMachine(Workshop current, BlockPos pos, Function<Machine, Machine> change) {
        List<WorkshopPart> parts = new ArrayList<>();
        for (WorkshopPart part : current.parts()) {
            if (part.pos().equals(pos) && part.machine().isPresent()) {
                parts.add(new WorkshopPart(part.pos(), part.kind(), Optional.of(change.apply(part.machine().get()))));
            } else {
                parts.add(part);
            }
        }
        return current.withParts(parts);
    }

    private static Outcome ordersFirst(ServerPlayer player, ServerLevel level, Workshop workshop, WorkshopAction action) {
        if (!isOwner(player, workshop)) {
            return Outcome.NOT_OWNER;
        }

        Workshops.of(level).update(workshop.id(), current -> current.withSettings(current.settings().withOrdersFirst(action.flag())));
        return Outcome.DONE;
    }

    /**
     * Changes a standing order on its seal. Only the owner may, as the seal's settings are the owner's, and the player must be allowed to interact
     * with the seal, as for a click on it.
     */
    private static Outcome standing(ServerPlayer player, ServerLevel level, Workshop workshop, WorkshopAction action) {
        boolean mayInteract = action.pos().map(seal -> level.mayInteract(player, seal)).orElse(true);
        Optional<Outcome> refused = standingGate(isOwner(player, workshop), mayInteract);
        if (refused.isPresent()) {
            return refused.get();
        }

        if (action.pos().isEmpty() || action.item().isEmpty()) {
            return Outcome.REFUSED;
        }

        return switch (StandingOrders.setAmount(level, workshop, action.pos().get(), action.index(), action.item(), action.expected(), action.amount())) {
            case CHANGED -> Outcome.DONE;
            case NOT_FOUND -> Outcome.UNLOADED;
            case CHANGED_MEANWHILE -> Outcome.CHANGED;
            case REFUSED -> Outcome.REFUSED;
        };
    }

    /**
     * The checks a standing edit passes before its seal is read: only the workshop's owner may change a standing amount, and the player must be
     * allowed to interact with the seal, as for a click on it.
     *
     * @param owner        whether the player is the workshop's owner
     * @param mayInteract  whether the player may interact with the seal, see {@link ServerLevel#mayInteract}
     * @return the outcome that refuses the edit, empty if both checks pass
     */
    public static Optional<Outcome> standingGate(boolean owner, boolean mayInteract) {
        if (!owner) {
            return Optional.of(Outcome.NOT_OWNER);
        }

        if (!mayInteract) {
            return Optional.of(Outcome.NOT_ALLOWED);
        }

        return Optional.empty();
    }

    /**
     * Only the owner of the workshop changes its delivery and its priority. A workshop without an owner has no one who may.
     */
    public static boolean isOwner(ServerPlayer player, Workshop workshop) {
        return workshop.owner().isPresent() && workshop.owner().get().equals(player.getUUID());
    }

    /**
     * @return the open order the action names, or empty if it is not open: a finished order or an unknown id
     */
    private static Optional<Order> openOrder(Workshop workshop, WorkshopAction action) {
        return action.order().flatMap(workshop::playerOrder);
    }
}
