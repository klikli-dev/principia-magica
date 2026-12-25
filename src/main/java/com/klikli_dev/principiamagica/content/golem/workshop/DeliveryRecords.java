// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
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
        data.collectingOf(order).ifPresent(record -> complete(data, record));
    }

    /**
     * Makes the record complete: it joins the player's waiting record of the workshop as far as it fits, and the rest stays in its own record, in
     * the {@link #nextStage()}. A record that is left empty is removed.
     */
    private static void complete(Workshops data, DeliveryRecord record) {
        DeliveryRecord.Stage next = nextStage();
        Optional<DeliveryRecord> waiting = data.waitingOf(record.workshop(), record.player());
        if (waiting.isEmpty()) {
            keepOrRemove(data, record.complete(next));
            noticeIfKept(data, record.id());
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
        // The joined items get a fresh try from a courier, see Couriers.joined
        Couriers.joined(waiting.get().id());
        keepOrRemove(data, record.withStacks(rest).complete(next));
        noticeIfKept(data, record.id());
    }

    private static void keepOrRemove(Workshops data, DeliveryRecord record) {
        if (record.stacks().isEmpty()) {
            data.removeRecord(record.id());
        } else {
            data.putRecord(record);
        }
    }

    /**
     * Records the id of a record that became a waiting record with items, so the player is told once, see {@link #onServerTick}. A record that was
     * removed is not told.
     */
    private static void noticeIfKept(Workshops data, UUID record) {
        if (data.record(record).isPresent()) {
            PENDING_NOTICE.add(record);
        }
    }

    /**
     * The waiting records whose player is not yet told that their items wait for them. Transient: a load does not tell again. A record is told once,
     * and only if its pickup chest did not take everything in the first pass.
     */
    private static final Set<UUID> PENDING_NOTICE = new HashSet<>();

    /**
     * Ends the records of a workshop that is gone, as its board breaks. A collecting record is completed, since its order goes with the workshop, and
     * the items it holds wait for the player. Every waiting record of the workshop is marked to be told once, from {@link #onServerTick}, where its
     * items can be collected: at any order board of its player, see {@link WorkshopSnapshot#recordsFor}.
     *
     * @param level    the level the workshop is saved in
     * @param workshop the workshop that ends
     */
    public static void abandon(ServerLevel level, UUID workshop) {
        Workshops data = Workshops.of(level);
        for (DeliveryRecord record : data.records()) {
            if (record.workshop().equals(workshop) && record.stage() == DeliveryRecord.Stage.COLLECTING && record.order().isPresent()) {
                collected(level, record.order().get());
            }
        }

        for (DeliveryRecord record : data.records()) {
            if (record.workshop().equals(workshop) && record.stage() == DeliveryRecord.Stage.WAITING_PICKUP) {
                PENDING_NOTICE.add(record.id());
            }
        }
    }

    /**
     * Cancels the collecting record of an order: the items it holds go back to the workshop's storage, as far as the containers have room. What has
     * no room is complete, as if the order had finished: it joins the waiting record or waits in its own, see {@link #collected}.
     *
     * @param level    the level the workshop is saved in
     * @param workshop the workshop of the order
     * @param order    the order that is cancelled
     */
    public static void cancelled(ServerLevel level, Workshop workshop, UUID order) {
        Workshops data = Workshops.of(level);
        Optional<DeliveryRecord> found = data.collectingOf(order);
        if (found.isEmpty()) {
            return;
        }

        List<StorageContainer> storage = loadedStorage(level, workshop);
        List<ItemStack> left = new ArrayList<>();
        for (ItemStack stack : found.get().stacks()) {
            int moved = CraftPlanning.returnToStorage(level, storage, stack);
            if (moved < stack.getCount()) {
                left.add(stack.copyWithCount(stack.getCount() - moved));
            }
        }
        complete(data, found.get().withStacks(left));
    }

    /**
     * @return the loaded containers of the workshop's storage, as seen by the first loaded golem with storage. Empty if none is loaded.
     */
    private static List<StorageContainer> loadedStorage(ServerLevel level, Workshop workshop) {
        WorkshopLookups lookups = new WorkshopLookups(level);
        for (GolemEntity golem : OrderAccounting.craftingGolems(level, workshop)) {
            Optional<StorageIndex> storage = lookups.storageOf(golem);
            if (storage.isPresent()) {
                return storage.get().linked().stream().filter(container -> level.isLoaded(container.pos())).toList();
            }
        }
        return List.of();
    }

    /**
     * The pickup chest of the workshop: its setting, or the delivery place when none is set. Empty if neither is set.
     */
    public static Optional<BlockPos> pickupOf(Workshop workshop) {
        return workshop.settings().pickup().or(() -> workshop.settings().delivery());
    }

    /**
     * The records a courier was promised for: an order to the player was finished while a courier might bring its items, see {@link #promiseCourier}.
     * Transient: a load makes no promise, the records then go on as the pickup chest says.
     */
    private static final Set<UUID> PROMISED = new HashSet<>();

    /**
     * A promised record whose courier gave up, as it left the record: what went into the pickup chest and what waits in the record. Told once, from
     * {@link #onServerTick}, see {@link OrderMessages#gaveUp}.
     *
     * @param record  the record's id
     * @param player  the player the record is for
     * @param item    the item of the record, a stack of one
     * @param total   how many items the record had
     * @param chest   the pickup chest the items went to; empty if none went into it
     * @param waiting how many items still wait in the record, at an order board
     * @param given   how many items the courier had already handed to the player, before it gave up
     * @param full    whether the player's inventory was full on a try of the courier, see {@link #FULL_INVENTORY}
     */
    public record GaveUp(UUID record, UUID player, ItemStack item, int total, Optional<BlockPos> chest, int waiting, int given, boolean full) {
    }

    /**
     * The records whose courier found the player's inventory full on a try: nothing fitted, or only part of the stack. The give-up message says it,
     * see {@link GaveUp#full}. Transient, and kept until the record leaves.
     */
    private static final Set<UUID> FULL_INVENTORY = new HashSet<>();

    /**
     * The give-ups of this tick, told by {@link #onServerTick}. Transient.
     */
    private static final List<GaveUp> GAVE_UP = new ArrayList<>();

    /**
     * How many items each record's courier handed to the player before it gave up, see {@link #noteHandedOver}. Transient, and kept until the record
     * leaves.
     */
    private static final Map<UUID, Integer> HANDED = new HashMap<>();

    /**
     * Notes how many items a courier handed over from a record, on one try. The give-up message says it, see {@link GaveUp#given}.
     *
     * @param record the record the items came from
     * @param count  how many items went to the player
     */
    public static void noteHandedOver(UUID record, int count) {
        if (count > 0) {
            HANDED.merge(record, count, Integer::sum);
        }
    }

    /**
     * Promises a courier for the items a player's finished order put into the player's waiting record in the workshop, when a courier may come for
     * them now, see {@link Couriers#keepsForCourier}. The promise is what the message of a finished order says: a golem brings the items.
     *
     * @param level    the level the workshop is saved in
     * @param workshop the workshop of the order
     * @param player   the player who placed the order
     * @return whether the items are promised to a courier
     */
    public static boolean promiseCourier(ServerLevel level, Workshop workshop, UUID player) {
        Optional<DeliveryRecord> waiting = Workshops.of(level).waitingOf(workshop.id(), player);
        if (waiting.isEmpty() || !Couriers.keepsForCourier(level, workshop, waiting.get())) {
            return false;
        }

        PROMISED.add(waiting.get().id());
        return true;
    }

    /**
     * Empties the complete records of the workshop into its pickup chest, as far as the chest has room, in one transaction per stack. A record that is
     * empty leaves. Nothing moves while the chest's chunk is not loaded, or when the workshop has no pickup chest. A record whose courier gave up goes
     * into the chest like any other, and the player is told where its items are, once, see {@link #GAVE_UP}. A promised record waits while the chest's
     * chunk is not loaded, so the place told is the place the items go.
     *
     * @return the complete records that still hold items after this pass, that were not promised: the items of these wait in their record
     */
    public static List<DeliveryRecord> emptyIntoPickup(ServerLevel level, Workshop workshop) {
        Workshops data = Workshops.of(level);
        List<DeliveryRecord> waiting = data.records().stream()
                .filter(record -> record.workshop().equals(workshop.id()) && record.stage() == DeliveryRecord.Stage.WAITING_PICKUP)
                .toList();
        if (waiting.isEmpty()) {
            return List.of();
        }

        Optional<BlockPos> pickup = pickupOf(workshop);
        Optional<ResourceHandler<ItemResource>> chest = pickupHandler(level, workshop);
        List<DeliveryRecord> left = new ArrayList<>();
        for (DeliveryRecord record : waiting) {
            // A record a courier may still bring to its player stays in the record: the chest gets it only when no courier comes, see Couriers
            if (Couriers.keepsForCourier(level, workshop, record)) {
                continue;
            }

            boolean promised = PROMISED.contains(record.id());
            if (promised && pickup.isPresent() && !level.isLoaded(pickup.get())) {
                continue;
            }
            PROMISED.remove(record.id());

            List<ItemStack> stacks = new ArrayList<>();
            for (ItemStack stack : record.stacks()) {
                int inserted = chest.map(handler -> insert(handler, stack)).orElse(0);
                if (stack.getCount() > inserted) {
                    stacks.add(stack.copyWithCount(stack.getCount() - inserted));
                }
            }

            DeliveryRecord kept = record.withStacks(stacks);
            keepOrRemove(data, kept);
            if (promised) {
                // The give-up message says where the items are: the pickup notice that the completion queued is not sent as well
                PENDING_NOTICE.remove(record.id());
                int waitingCount = kept.count();
                int inChest = record.count() - waitingCount;
                ItemStack item = record.stacks().isEmpty() ? ItemStack.EMPTY : record.stacks().get(0).copyWithCount(1);
                boolean full = FULL_INVENTORY.remove(record.id());
                GAVE_UP.add(new GaveUp(record.id(), record.player(), item, record.count(), inChest > 0 ? pickup : Optional.empty(), waitingCount,
                        HANDED.getOrDefault(record.id(), 0), full));
            } else if (!stacks.isEmpty()) {
                left.add(kept);
            }
        }
        return List.copyOf(left);
    }

    /**
     * @return the item handler of the pickup chest, if the chest is linked to the workshop and its chunk is loaded
     */
    private static Optional<ResourceHandler<ItemResource>> pickupHandler(ServerLevel level, Workshop workshop) {
        Optional<BlockPos> pickup = pickupOf(workshop);
        if (pickup.isEmpty()) {
            return Optional.empty();
        }

        BlockPos key = WorkshopDelivery.keyOf(level, pickup.get());
        return WorkshopDelivery.links(level, workshop).stream()
                .filter(link -> WorkshopDelivery.keyOf(level, link.pos()).equals(key) && level.isLoaded(link.pos()))
                .findFirst()
                .flatMap(link -> handlerOf(level, link));
    }

    private static Optional<ResourceHandler<ItemResource>> handlerOf(ServerLevel level, ContainerLink link) {
        return Optional.ofNullable(level.getCapability(Capabilities.Item.BLOCK, link.pos(), link.side()));
    }

    /**
     * Inserts as much of the stack as the handler takes, in one transaction.
     *
     * @return how many items went in
     */
    private static int insert(ResourceHandler<ItemResource> handler, ItemStack stack) {
        try (Transaction transaction = Transaction.openRoot()) {
            int inserted = handler.insert(ItemResource.of(stack), stack.getCount(), transaction);
            if (inserted > 0) {
                transaction.commit();
            }
            return inserted;
        }
    }

    /**
     * Ticks of the server: every {@link #PICKUP_TICKS}, each loaded workshop's complete records are emptied into its pickup chest.
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Workshops data = Workshops.of(server.overworld());
        PENDING_NOTICE.removeIf(record -> data.record(record).isEmpty());
        PROMISED.removeIf(record -> data.record(record).isEmpty());
        FULL_INVENTORY.removeIf(record -> data.record(record).isEmpty());
        HANDED.keySet().removeIf(record -> data.record(record).isEmpty());
        for (Workshop workshop : data.all()) {
            if (!dueAt(server.getTickCount(), workshop.id())) {
                continue;
            }

            ServerLevel level = CraftableCounts.levelOf(server, workshop);
            if (level == null) {
                continue;
            }

            // A record that still holds items after the chest's pass waits for its player: told once, see PENDING_NOTICE
            for (DeliveryRecord record : emptyIntoPickup(level, workshop)) {
                if (PENDING_NOTICE.remove(record.id())) {
                    OrderMessages.pickupWaiting(server, record);
                }
            }
        }

        // The promised records whose courier gave up are told where their items are, once
        for (GaveUp gaveUp : GAVE_UP) {
            OrderMessages.gaveUp(server, gaveUp);
        }
        GAVE_UP.clear();

        // A record whose workshop is gone has no chest: its player is told once where to take it, see abandon
        if (server.getTickCount() % PICKUP_TICKS == 0) {
            for (DeliveryRecord record : data.records()) {
                if (record.stage() == DeliveryRecord.Stage.WAITING_PICKUP && data.get(record.workshop()).isEmpty() && PENDING_NOTICE.remove(record.id())) {
                    OrderMessages.pickupWaiting(server, record);
                }
            }
        }
    }

    /**
     * How often the complete records are checked, in ticks: every half second, spread over the workshops by their offset.
     */
    public static final int PICKUP_TICKS = 10;

    /**
     * @return whether the workshop's records are checked at the tick: once in each period of {@link #PICKUP_TICKS}, offset by the workshop
     */
    static boolean dueAt(long tick, UUID workshop) {
        long offset = Math.floorMod(workshop.hashCode(), PICKUP_TICKS);
        return Math.floorMod(tick + offset, (long) PICKUP_TICKS) == 0;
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
            FULL_INVENTORY.add(record.id());
            return Result.NOTHING_FITS;
        }

        inventory.setChanged();
        if (left.isEmpty()) {
            data.removeRecord(record.id());
            return Result.GIVEN_ALL;
        }

        // Only part fitted, so the inventory is full
        FULL_INVENTORY.add(record.id());
        data.putRecord(record.withStacks(left));
        return Result.GIVEN_PART;
    }

    /**
     * @return how many of the stack's items the inventory has room for, counted the way {@link Inventory#add} fills it: the main slots, and the offhand
     * for a stack that stacks, but only where the offhand already holds the same item: {@link Inventory#add} never puts an item into an empty offhand.
     * A damaged stack takes a free main slot and nothing else.
     */
    static int fitCount(Inventory inventory, ItemStack stack) {
        int max = inventory.getMaxStackSize(stack);
        int room = 0;
        for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
            room += roomIn(inventory.getItem(slot), stack, max);
        }

        ItemStack offhand = inventory.getItem(Inventory.SLOT_OFFHAND);
        if (stack.isStackable() && !stack.isDamaged() && !offhand.isEmpty()) {
            room += roomIn(offhand, stack, max);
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
