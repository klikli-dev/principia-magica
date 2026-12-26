// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSettings;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the workshop state: the saved form of the workshops, orders, parts and settings, and the pure rules of the order list.
 */
public class WorkshopGameTests {

    /**
     * A workshop with every field set to a value that is not the default: a board, a storage, a part, two orders (one delivered partly, one with
     * a target and one without), settings with a delivery container, orders after stock and two favourites.
     */
    static Workshop richWorkshop(GameTestHelper helper, UUID id) {
        GlobalPos board = GlobalPos.of(helper.getLevel().dimension(), new BlockPos(1, 2, 3));
        Order torches = new Order(UUID.randomUUID(), new ItemStack(Items.TORCH), 64, 16, Optional.of(new BlockPos(4, 5, 6)),
                Optional.of(UUID.randomUUID()), 77L);
        Order sticks = new Order(UUID.randomUUID(), new ItemStack(Items.STICK), 8, 0, Optional.empty(), Optional.empty(), 99L);
        WorkshopSettings settings = new WorkshopSettings(Optional.of(new BlockPos(7, 8, 9)), false,
                List.of(new ItemStack(Items.TORCH), new ItemStack(Items.STICK)));
        return new Workshop(id, Optional.of(board), Optional.of(UUID.randomUUID()),
                List.of(new WorkshopPart(new BlockPos(10, 2, 10), PartKind.SHELF)),
                List.of(torches, sticks), Optional.empty(), List.of(), settings, Optional.of(UUID.randomUUID()), 1, false);
    }

    /**
     * @return the workshop encoded with its codec, as the save writes it
     */
    static Tag encode(Workshops data) {
        return Workshops.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
    }

    /**
     * A saved workshop with every field set round trips to an equal workshop: the board, storage, parts, orders with their delivered count, target,
     * placer and time, and the settings with delivery, priority and favourites.
     */
    public static void workshopRoundTripKeepsEverything(GameTestHelper helper) {
        UUID id = UUID.randomUUID();
        Workshop original = richWorkshop(helper, id);
        Workshops data = new Workshops();
        data.put(original);

        Workshops decoded = Workshops.CODEC.parse(NbtOps.INSTANCE, encode(data)).getOrThrow();
        Workshop loaded = decoded.get(id).orElseThrow(() -> new IllegalStateException("The workshop should be saved"));
        helper.assertTrue(loaded.equals(original), "A saved workshop should load equal to what was saved: " + loaded + " vs " + original);
        helper.assertTrue(loaded.orders().get(0).delivered() == 16, "The delivered count of the first order should survive, is " + loaded.orders().get(0).delivered());
        helper.assertTrue(sameStacks(loaded.settings().favourites(), List.of(new ItemStack(Items.TORCH), new ItemStack(Items.STICK))),
                "The favourites should keep their order and their components");
        helper.succeed();
    }

    /**
     * An order's stack keeps its item and its components, and its count is one: the amount is the order's own field.
     */
    public static void orderRoundTripKeepsItemAndAmount(GameTestHelper helper) {
        Order order = new Order(UUID.randomUUID(), new ItemStack(Items.CAKE, 5), 3, 1, Optional.empty(), Optional.empty(), 5L);
        helper.assertTrue(order.result().getCount() == 1, "An order's result is a stack of one");
        Order decoded = Order.CODEC.parse(NbtOps.INSTANCE, Order.CODEC.encodeStart(NbtOps.INSTANCE, order).getOrThrow()).getOrThrow();
        helper.assertTrue(decoded.equals(order), "An order should load equal, got " + decoded);
        helper.assertTrue(decoded.amount() == 3 && decoded.delivered() == 1 && decoded.result().is(Items.CAKE),
                "The item and amounts should survive: " + decoded);
        helper.succeed();
    }

    /**
     * A workshop with more parts than it links is dropped alone when the save loads: the bound guards the decoded state, and the other workshops still load.
     */
    public static void partsAreBoundedOnDecode(GameTestHelper helper) {
        UUID id = UUID.randomUUID();
        Workshop workshop = Workshop.empty(id).withParts(List.of(new WorkshopPart(new BlockPos(0, 0, 0), PartKind.SHELF)));
        Workshops data = new Workshops();
        data.put(workshop);
        ListTag saved = (ListTag) encode(data);
        CompoundTag entry = (CompoundTag) saved.get(0);
        ListTag parts = (ListTag) entry.get("parts");
        for (int index = 0; index < Workshop.MAX_PARTS; index++) {
            parts.add(parts.get(0).copy());
        }

        Workshops back = Workshops.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(back.get(id).isEmpty(), "A workshop with " + (Workshop.MAX_PARTS + 1) + " parts is dropped");
        helper.succeed();
    }

    /**
     * A save made before the settings, the parts and the orders existed loads: the workshop has the default settings and nothing linked.
     */
    public static void oldWorkshopSaveLoadsWithDefaults(GameTestHelper helper) {
        UUID id = UUID.randomUUID();
        Workshops data = new Workshops();
        data.put(Workshop.empty(id));
        ListTag saved = (ListTag) encode(data);
        CompoundTag entry = (CompoundTag) saved.get(0);
        entry.remove("settings");
        entry.remove("parts");
        entry.remove("orders");

        Workshops decoded = Workshops.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        Workshop loaded = decoded.get(id).orElseThrow();
        helper.assertTrue(loaded.settings().equals(WorkshopSettings.DEFAULT), "The settings should default");
        helper.assertTrue(loaded.parts().isEmpty() && loaded.orders().isEmpty(), "Nothing should be linked or ordered");
        helper.assertTrue(loaded.board().isEmpty() && loaded.storage().isEmpty(), "A workshop without a board has no board");
        helper.succeed();
    }

    /**
     * A world that never had a workshop loads with none, and a save with two entries of one id keeps the first.
     */
    public static void emptyWorldAndDuplicateIdsLoad(GameTestHelper helper) {
        Workshops empty = Workshops.CODEC.parse(NbtOps.INSTANCE, encode(new Workshops())).getOrThrow();
        helper.assertTrue(empty.all().isEmpty(), "A world without workshops has none");

        UUID id = UUID.randomUUID();
        Workshop first = Workshop.empty(id).withStorage(Optional.of(UUID.randomUUID()));
        Workshops data = new Workshops();
        data.put(first);
        ListTag saved = (ListTag) encode(data);
        saved.add(Workshop.CODEC.encodeStart(NbtOps.INSTANCE, Workshop.empty(id)).getOrThrow());

        Workshops decoded = Workshops.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(decoded.all().size() == 1, "Two entries of one id should load as one workshop");
        helper.assertTrue(decoded.get(id).orElseThrow().equals(first), "The first entry of an id should win");
        helper.succeed();
    }

    /**
     * Moving an order to the top keeps the others in their order, replacing keeps the priority, and removing takes only the one order.
     */
    public static void orderListKeepsPriority(GameTestHelper helper) {
        Order first = order(Items.TORCH, 4);
        Order second = order(Items.STICK, 8);
        Order third = order(Items.CAKE, 2);
        Workshop workshop = Workshop.empty(UUID.randomUUID()).withOrders(List.of(first, second, third));

        helper.assertTrue(workshop.moveOrderToTop(third.id()).orders().equals(List.of(third, first, second)),
                "Moving the last order to the top should put it first");
        Order bigger = new Order(second.id(), second.result(), 16, 0, Optional.empty(), Optional.empty(), 0L);
        helper.assertTrue(workshop.replaceOrder(bigger).orders().get(1).equals(bigger), "A replaced order keeps its place");
        helper.assertTrue(workshop.removeOrder(second.id()).orders().equals(List.of(first, third)), "Removing takes only that order");
        helper.assertTrue(workshop.moveOrderToTop(UUID.randomUUID()).equals(workshop), "Moving an unknown order changes nothing");
        helper.succeed();
    }

    /**
     * Delivering never goes above the amount, and an order is finished once it reaches the amount.
     */
    public static void orderDeliveredNeverExceedsAmount(GameTestHelper helper) {
        Order order = order(Items.TORCH, 8);
        helper.assertTrue(order.withDelivered(5).remaining() == 3, "Five of eight leaves three");
        helper.assertTrue(order.withDelivered(20).finished() && order.withDelivered(20).delivered() == 8,
                "Delivering past the amount stops at the amount");
        helper.succeed();
    }

    /**
     * The workshop settings: a favourite is pinned once, unpinning removes it, and the list is capped.
     */
    public static void favouritesPinAndUnpin(GameTestHelper helper) {
        WorkshopSettings settings = WorkshopSettings.DEFAULT.withFavourite(new ItemStack(Items.TORCH), true)
                .withFavourite(new ItemStack(Items.TORCH), true);
        helper.assertTrue(sameStacks(settings.favourites(), List.of(new ItemStack(Items.TORCH))), "A favourite is pinned once");
        helper.assertTrue(settings.withFavourite(new ItemStack(Items.TORCH), false).favourites().isEmpty(), "Unpinning removes it");
        WorkshopSettings full = WorkshopSettings.DEFAULT;
        for (int index = 0; index < WorkshopSettings.MAX_FAVOURITES + 5; index++) {
            full = full.withFavourite(new ItemStack(index == 0 ? Items.TORCH : Items.STICK), true);
        }
        helper.assertTrue(full.favourites().size() <= WorkshopSettings.MAX_FAVOURITES, "The favourites are capped");
        helper.succeed();
    }

    /**
     * Two results of one item with different components are two favourites, not one: the list is kept by item and components.
     */
    public static void favouritesKeepComponents(GameTestHelper helper) {
        ItemStack plain = new ItemStack(Items.POTION);
        ItemStack named = new ItemStack(Items.POTION);
        named.set(net.minecraft.core.component.DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Healing"));
        WorkshopSettings settings = WorkshopSettings.DEFAULT.withFavourite(plain, true).withFavourite(named, true);
        helper.assertTrue(settings.favourites().size() == 2, "Two potions with different components are two favourites, there are " + settings.favourites().size());
        helper.assertTrue(settings.isFavourite(named) && settings.isFavourite(plain), "Both potions are favourites");
        helper.assertTrue(settings.withFavourite(named, false).favourites().size() == 1 && settings.withFavourite(named, false).isFavourite(plain),
                "Unpinning one potion keeps the other");
        helper.succeed();
    }

    /**
     * Whether two lists of stacks hold the same items with the same components and counts, in the same order.
     */
    static boolean sameStacks(List<ItemStack> a, List<ItemStack> b) {
        if (a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            if (!ItemStack.isSameItemSameComponents(a.get(i), b.get(i)) || a.get(i).getCount() != b.get(i).getCount()) {
                return false;
            }
        }
        return true;
    }

    static Order order(Item item, int amount) {
        return new Order(UUID.randomUUID(), new ItemStack(item), amount, 0, Optional.empty(), Optional.empty(), 0L);
    }
}
