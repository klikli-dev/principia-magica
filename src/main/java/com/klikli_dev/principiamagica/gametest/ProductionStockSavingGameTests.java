// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.StockOrder;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The hidden stock order of a workshop, see {@link StockOrder}: it is found like an order, is in none of the lists, and is saved with its
 * production.
 */
public final class ProductionStockSavingGameTests {

    private static final UUID ORDER = new UUID(8, 1);
    private static final UUID PLAYER_ORDER = new UUID(8, 2);
    private static final UUID WORKSHOP = new UUID(8, 3);
    private static final BlockPos CONTAINER = new BlockPos(3, 2, 3);

    private ProductionStockSavingGameTests() {
    }

    private static StockOrder stockOrder() {
        Order order = new Order(ORDER, new ItemStack(Items.OAK_PLANKS), 4, 0, Optional.of(CONTAINER), Optional.empty(), 7L);
        return new StockOrder(order, CONTAINER, new ItemStack(Items.OAK_PLANKS), 16);
    }

    private static Workshop workshop() {
        Order player = new Order(PLAYER_ORDER, new ItemStack(Items.CHEST), 1, 0, Optional.empty(), Optional.empty(), 1L);
        return Workshop.empty(WORKSHOP).withOrders(List.of(player)).withStock(Optional.of(stockOrder()));
    }

    /**
     * The stock order is found by its id and is the last of the producing orders, but it is not an open order: moving it to the top changes nothing,
     * and finishing it does not move it to the history.
     */
    public static void isFoundAndInNoList(GameTestHelper helper) {
        Workshop workshop = workshop();
        helper.assertTrue(workshop.orders().size() == 1 && workshop.order(ORDER).isPresent() && workshop.playerOrder(ORDER).isEmpty(),
                "The stock order is found, and is no open order: " + workshop.orders());
        helper.assertTrue(workshop.producingOrders().size() == 2 && workshop.producingOrders().getLast().id().equals(ORDER),
                "It is the last of the producing orders: " + workshop.producingOrders());
        helper.assertTrue(workshop.moveOrderToTop(ORDER).equals(workshop), "It cannot be moved up");
        helper.assertTrue(workshop.removeOrder(ORDER).equals(workshop), "It cannot be cancelled");

        Workshop finished = workshop.updateOrder(workshop.order(ORDER).orElseThrow().withDelivered(4));
        helper.assertTrue(finished.finished().isEmpty() && finished.orders().size() == 1 && finished.order(ORDER).orElseThrow().finished(),
                "A finished stock order stays the stock order: " + finished);
        helper.succeed();
    }

    /**
     * The stock order is saved with its production and loads with it. Without its production, or with an item that does not load, the stock order
     * alone is dropped. A workshop saved before stock orders loads without one.
     */
    public static void savesWithItsProduction(GameTestHelper helper) {
        Workshops data = new Workshops();
        data.put(workshop());
        data.putProduction(ProductionRecordGameTests.production(ORDER, WORKSHOP));

        Tag saved = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        Workshops loaded = Workshops.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(loaded.get(WORKSHOP).orElseThrow().equals(workshop()), "The workshop comes back with its stock order, got "
                + loaded.get(WORKSHOP));

        data.removeProduction(ORDER);
        Tag orphan = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, data).getOrThrow();
        Workshop without = Workshops.CODEC.parse(NbtOps.INSTANCE, orphan).getOrThrow().get(WORKSHOP).orElseThrow();
        helper.assertTrue(without.stock().isEmpty() && without.orders().size() == 1, "A stock order without its production is dropped: " + without);

        CompoundTag damaged = (CompoundTag) Workshop.CODEC.encodeStart(NbtOps.INSTANCE, workshop()).getOrThrow();
        ((ListTag) damaged.get("stock_order")).getCompoundOrEmpty(0).getCompoundOrEmpty("item").putString("id", "principiamagica:no_such_item");
        Workshop kept = Workshop.CODEC.parse(NbtOps.INSTANCE, damaged).getOrThrow();
        helper.assertTrue(kept.stock().isEmpty() && kept.orders().size() == 1, "A stock order that does not load is dropped alone: " + kept);

        CompoundTag old = (CompoundTag) Workshop.CODEC.encodeStart(NbtOps.INSTANCE, workshop().withStock(Optional.empty())).getOrThrow();
        old.remove("stock_order");
        helper.assertTrue(Workshop.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow().stock().isEmpty(), "An old save has no stock order");
        helper.succeed();
    }
}
