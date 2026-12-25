// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The operations on the delivery records: what goes in, and what the player takes out. Each step moves items from one owner to the other in one go, so
 * an item is never in two places and never in none: what does not fit stays with its owner.
 * <p>
 * A hand over never calls {@link Inventory#add} with more than the inventory has room for. The inventory's add gives a creative player's overflow away
 * for nothing, so the room is counted first, and only that much is added.
 */
public final class DeliveryRecords {

    /**
     * The outcome of a hand over.
     */
    public enum Result {
        /** Every item of the record went into the player's inventory, and the record left. */
        GIVEN_ALL,
        /** Some items went into the player's inventory; the rest stays in the record. */
        GIVEN_PART,
        /** The inventory has no room for any item of the record. Nothing moved. */
        NOTHING_FITS,
        /** The player is neither the record's player nor the owner of its workshop. Nothing moved. */
        NOT_YOURS,
        /** The player cannot receive items now, a spectator. Nothing moved. */
        UNAVAILABLE,
        /** The record is gone. Nothing moved. */
        GONE
    }

    private DeliveryRecords() {
    }

    /**
     * Puts the stack into the record of the player in the workshop, and starts the record if none exists. Stacks of the same item join; a stack
     * that does not stack takes a stack of its own. Items beyond {@link DeliveryRecord#MAX_STACKS} stacks, and a new record beyond the save's room,
     * are not taken.
     *
     * @return how many items did not fit, and stay with their owner. Zero if all of them went in.
     */
    public static int deposit(ServerLevel level, UUID workshop, UUID player, UUID order, ItemStack stack) {
        if (stack.isEmpty()) {
            return 0;
        }

        Workshops data = Workshops.of(level);
        Optional<DeliveryRecord> existing = data.collectingOf(order);
        if (existing.isEmpty() && !data.hasRoomForRecord()) {
            return stack.getCount();
        }

        Filled filled = fill(existing.map(DeliveryRecord::stacks).orElse(List.of()), stack);
        if (filled.left() == stack.getCount()) {
            return filled.left();
        }

        DeliveryRecord record = existing.orElseGet(() -> new DeliveryRecord(UUID.randomUUID(), workshop, player, List.of(),
                DeliveryRecord.Stage.COLLECTING, Optional.empty(), level.getGameTime(), Optional.of(order)));
        data.putRecord(record.withStacks(filled.stacks()));
        return filled.left();
    }

    /**
     * @return how many of the stack's items the order's record would take now, without changing it: the same count {@link #deposit} returns the rest
     * of. Zero if the save has no room for the order's first record.
     */
    public static int room(ServerLevel level, UUID order, ItemStack stack) {
        Workshops data = Workshops.of(level);
        Optional<DeliveryRecord> existing = data.collectingOf(order);
        if (stack.isEmpty() || existing.isEmpty() && !data.hasRoomForRecord()) {
            return 0;
        }
        return stack.getCount() - fill(existing.map(DeliveryRecord::stacks).orElse(List.of()), stack).left();
    }

    /**
     * What comes after the items of a record are all collected. For now the items wait in the record for the player to pick them up; a courier
     * that carries them to the player is the next step, and it changes only this method.
     *
     * @return the stage a complete record is in
     */
    public static DeliveryRecord.Stage nextStage() {
        return DeliveryRecord.Stage.WAITING_PICKUP;
    }

    /**
     * Called when an order to the player is complete: every item of it is in its record. The record is no longer collecting: it moves on to the
     * {@link #nextStage()}. If the player already has a complete record in the workshop, the items join it, as far as they fit; the rest, and the
     * whole record when no complete record exists, stays in the record of the order. A record that is empty is removed.
     *
     * @param level the level the workshop is saved in
     * @param order the order that is complete
     */
    public static void collected(ServerLevel level, UUID order) {
        Workshops data = Workshops.of(level);
        Optional<DeliveryRecord> found = data.collectingOf(order);
        if (found.isEmpty()) {
            return;
        }

        DeliveryRecord record = found.get();
        DeliveryRecord.Stage next = nextStage();
        Optional<DeliveryRecord> waiting = data.waitingOf(record.workshop(), record.player());
        if (waiting.isEmpty()) {
            keepOrRemove(data, record.complete(next));
            return;
        }

        List<ItemStack> joined = waiting.get().stacks();
        List<ItemStack> rest = new ArrayList<>();
        for (ItemStack stack : record.stacks()) {
            Filled filled = fill(joined, stack);
            joined = filled.stacks();
            if (filled.left() > 0) {
                rest.add(stack.copyWithCount(filled.left()));
            }
        }

        data.putRecord(waiting.get().withStacks(joined));
        keepOrRemove(data, record.withStacks(rest).complete(next));
    }

    private static void keepOrRemove(Workshops data, DeliveryRecord record) {
        if (record.stacks().isEmpty()) {
            data.removeRecord(record.id());
        } else {
            data.putRecord(record);
        }
    }

    /**
     * The stacks after the stack's items are put into them, and what is left over.
     *
     * @param stacks the stacks now
     * @param left   the items that did not fit
     */
    private record Filled(List<ItemStack> stacks, int left) {
    }

    /**
     * Fills the stacks with the stack's items: stacks of the same item join up to the stack size, then new stacks are started while there are fewer than
     * {@link DeliveryRecord#MAX_STACKS}. Does not change its arguments.
     */
    private static Filled fill(List<ItemStack> held, ItemStack stack) {
        List<ItemStack> stacks = new ArrayList<>(held);
        int max = stack.getMaxStackSize();
        int left = stack.getCount();
        for (int i = 0; i < stacks.size() && left > 0; i++) {
            ItemStack existing = stacks.get(i);
            if (existing.isStackable() && ItemStack.isSameItemSameComponents(existing, stack)) {
                int move = Math.min(max - existing.getCount(), left);
                if (move > 0) {
                    stacks.set(i, existing.copyWithCount(existing.getCount() + move));
                    left -= move;
                }
            }
        }

        while (left > 0 && stacks.size() < DeliveryRecord.MAX_STACKS) {
            int move = Math.min(max, left);
            stacks.add(stack.copyWithCount(move));
            left -= move;
        }
        return new Filled(stacks, left);
    }

    /**
     * Hands the record's items to the player, as many as the inventory takes. The record's player and the workshop's owner may take a record; a
     * spectator may not, and nothing is given to a spectator. A record that is left empty is removed.
     *
     * @return the outcome, see {@link Result}
     */
    public static Result handOver(ServerLevel level, Player player, UUID recordId) {
        Workshops data = Workshops.of(level);
        Optional<DeliveryRecord> found = data.record(recordId);
        if (found.isEmpty()) {
            return Result.GONE;
        }

        DeliveryRecord record = found.get();
        boolean owner = data.get(record.workshop()).flatMap(Workshop::owner).filter(player.getUUID()::equals).isPresent();
        if (!record.player().equals(player.getUUID()) && !owner) {
            return Result.NOT_YOURS;
        }

        if (player.isSpectator()) {
            return Result.UNAVAILABLE;
        }

        Inventory inventory = player.getInventory();
        List<ItemStack> left = new ArrayList<>();
        int moved = 0;
        for (ItemStack stack : record.stacks()) {
            int fit = fitCount(inventory, stack);
            int given = 0;
            if (fit > 0) {
                ItemStack part = stack.copyWithCount(fit);
                inventory.add(part);
                given = fit - part.getCount();
            }

            moved += given;
            if (stack.getCount() > given) {
                left.add(stack.copyWithCount(stack.getCount() - given));
            }
        }

        if (moved == 0) {
            return Result.NOTHING_FITS;
        }

        inventory.setChanged();
        if (left.isEmpty()) {
            data.removeRecord(record.id());
            return Result.GIVEN_ALL;
        }

        data.putRecord(record.withStacks(left));
        return Result.GIVEN_PART;
    }

    /**
     * @return how many of the stack's items the inventory has room for, counted the way {@link Inventory#add} fills it: the main slots, and the offhand
     * for a stack that stacks. A damaged stack takes a free main slot and nothing else.
     */
    static int fitCount(Inventory inventory, ItemStack stack) {
        int max = inventory.getMaxStackSize(stack);
        int room = 0;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            room += roomIn(inventory.getItem(slot), stack, max);
        }

        if (stack.isStackable() && !stack.isDamaged()) {
            room += roomIn(inventory.getItem(Inventory.SLOT_OFFHAND), stack, max);
        }
        return Math.min(stack.getCount(), room);
    }

    private static int roomIn(ItemStack slot, ItemStack stack, int max) {
        if (slot.isEmpty()) {
            return stack.isDamaged() ? 1 : max;
        }

        if (slot.isStackable() && ItemStack.isSameItemSameComponents(slot, stack)) {
            return Math.max(0, max - slot.getCount());
        }
        return 0;
    }
}
