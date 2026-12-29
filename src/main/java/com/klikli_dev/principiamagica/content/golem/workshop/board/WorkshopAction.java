// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopStock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;
import java.util.UUID;

/**
 * One edit the order board's screen asks the server for. The fields a kind does not use are empty or zero. The server validates every action, see
 * {@link WorkshopBoardActions}; an unknown kind from a client becomes {@link Kind#NONE}, so decoding never fails on it.
 *
 * @param kind   what to do
 * @param order  the open order the action is about, for cancel, move to top and take record
 * @param pos    the container of an order's delivery, the delivery place, the pickup chest, or the machine
 * @param item   the item: the one to order, the favourite, or the stock target
 * @param amount the amount to order, the stock target amount, or the role ordinal of a machine side
 * @param index  the side ordinal of a machine side
 * @param flag   the new state: the favourite, orders first, or an order to the player
 */
public record WorkshopAction(Kind kind, Optional<UUID> order, Optional<BlockPos> pos, ItemStack item, int amount, int index, boolean flag) {

    /**
     * What an action does.
     */
    public enum Kind {
        /** Sent by a client that knows no action of this number. The server ignores it. */
        NONE,
        /**
         * Places an order for the item, with the amount, and the delivery place in {@link #pos} if there is one. With {@link #flag} set the order goes
         * to the player who places it, see {@link WorkshopOrders#placeToPlayer}, and {@link #pos} is ignored.
         */
        PLACE_ORDER,
        /** Cancels the open order. */
        CANCEL_ORDER,
        /** Moves the open order to the front of the priority list. */
        MOVE_TOP,
        /** Pins or unpins the item as a favourite, see {@link #flag}. */
        SET_FAVOURITE,
        /** Sets the delivery place to the linked container in {@link #pos}, or to the storage rules when {@link #pos} is empty. */
        SET_DELIVERY,
        /** Sets whether golems take orders before the stock targets, see {@link #flag}. */
        SET_ORDERS_FIRST,
        /** Sets the workshop-wide stock target for {@link #item} to {@link #amount}; zero removes it, see {@link WorkshopStock#setTarget}. */
        SET_STOCK_TARGET,
        /** Clears the batch of the machine at {@link #pos}: its claim ends, its inputs and owed results go to the player. Appended last, see the codec. */
        CLEAR_MACHINE,
        /** Sets the role of one side of the machine at {@link #pos}: {@link #index} is the side's ordinal, {@link #amount} the role's ordinal. */
        SET_MACHINE_SIDE,
        /** Sets the pickup chest to the linked container in {@link #pos}, or to the delivery place when {@link #pos} is empty. Owner only. */
        SET_PICKUP,
        /** Takes the waiting delivery record named by {@link #order}, the record's id, into the player's inventory as far as it fits. */
        TAKE_RECORD,
        /** Moves written recipe tablets from loaded crafting golems into free slots of loaded linked tablet shelves. Owner only. */
        MOVE_TABLETS_TO_SHELF
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, WorkshopAction> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(WorkshopAction::kindOf, Kind::ordinal), WorkshopAction::kind,
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), WorkshopAction::order,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), WorkshopAction::pos,
            ItemStack.OPTIONAL_STREAM_CODEC, WorkshopAction::item,
            ByteBufCodecs.VAR_INT, WorkshopAction::amount,
            ByteBufCodecs.VAR_INT, WorkshopAction::index,
            ByteBufCodecs.BOOL, WorkshopAction::flag,
            WorkshopAction::new
    );

    /**
     * @return the action that sets the role of one side of the machine at the position
     */
    public static WorkshopAction machineSide(BlockPos machine, Direction side, MachineSide role) {
        return new WorkshopAction(Kind.SET_MACHINE_SIDE, Optional.empty(), Optional.of(machine), ItemStack.EMPTY, role.ordinal(), side.ordinal(), false);
    }

    /**
     * @return the action that clears the batch of the machine at the position, see {@code MachineBatches#clear}
     */
    public static WorkshopAction clearMachine(BlockPos machine) {
        return new WorkshopAction(Kind.CLEAR_MACHINE, Optional.empty(), Optional.of(machine), ItemStack.EMPTY, 0, 0, false);
    }

    /**
     * @return the action that sets the pickup chest, or clears it so the delivery place is used
     */
    public static WorkshopAction pickupChest(Optional<BlockPos> container) {
        return new WorkshopAction(Kind.SET_PICKUP, Optional.empty(), container, ItemStack.EMPTY, 0, 0, false);
    }

    /**
     * @return the action that takes a waiting delivery record into the player's inventory
     */
    public static WorkshopAction takeRecord(UUID record) {
        return new WorkshopAction(Kind.TAKE_RECORD, Optional.of(record), Optional.empty(), ItemStack.EMPTY, 0, 0, false);
    }

    /**
     * @return the action that moves written recipe tablets from loaded crafting golems to loaded linked shelves
     */
    public static WorkshopAction moveTabletsToShelf() {
        return new WorkshopAction(Kind.MOVE_TABLETS_TO_SHELF, Optional.empty(), Optional.empty(), ItemStack.EMPTY, 0, 0, false);
    }

    private static Kind kindOf(int id) {
        return id >= 0 && id < Kind.values().length ? Kind.values()[id] : Kind.NONE;
    }

    /**
     * @return the action that places an order for the item
     */
    public static WorkshopAction placeOrder(ItemStack item, int amount, Optional<BlockPos> delivery) {
        return placeOrder(item, amount, delivery, false);
    }

    /**
     * @return the action that places an order for the item, to the delivery place, or to the player who places it when {@code toPlayer} is set
     */
    public static WorkshopAction placeOrder(ItemStack item, int amount, Optional<BlockPos> delivery, boolean toPlayer) {
        return new WorkshopAction(Kind.PLACE_ORDER, Optional.empty(), delivery, item, amount, 0, toPlayer);
    }

    /**
     * @return the action that cancels an open order
     */
    public static WorkshopAction cancelOrder(UUID order) {
        return new WorkshopAction(Kind.CANCEL_ORDER, Optional.of(order), Optional.empty(), ItemStack.EMPTY, 0, 0, false);
    }

    /**
     * @return the action that moves an open order to the front
     */
    public static WorkshopAction moveToTop(UUID order) {
        return new WorkshopAction(Kind.MOVE_TOP, Optional.of(order), Optional.empty(), ItemStack.EMPTY, 0, 0, false);
    }

    /**
     * @return the action that pins or unpins a favourite
     */
    public static WorkshopAction favourite(ItemStack item, boolean favourite) {
        return new WorkshopAction(Kind.SET_FAVOURITE, Optional.empty(), Optional.empty(), item, 0, 0, favourite);
    }

    /**
     * @return the action that sets the delivery place
     */
    public static WorkshopAction delivery(Optional<BlockPos> container) {
        return new WorkshopAction(Kind.SET_DELIVERY, Optional.empty(), container, ItemStack.EMPTY, 0, 0, false);
    }

    /**
     * @return the action that sets whether orders come before the stock targets
     */
    public static WorkshopAction ordersFirst(boolean ordersFirst) {
        return new WorkshopAction(Kind.SET_ORDERS_FIRST, Optional.empty(), Optional.empty(), ItemStack.EMPTY, 0, 0, ordersFirst);
    }

    /**
     * @return the action that sets the workshop-wide stock target for the item, or removes it when {@code amount} is 0
     */
    public static WorkshopAction stockTarget(ItemStack item, int amount) {
        return new WorkshopAction(Kind.SET_STOCK_TARGET, Optional.empty(), Optional.empty(), item, amount, 0, false);
    }
}
