// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the orders of a workshop: amounts in whole crafts, placing, cancelling and priority, the accounting of claims and deliveries, and the
 * runs of golems for an order, which deliver exactly the amount and return what they cannot deliver. The accounting invariant of
 * {@link OrderAccounting} is asserted at every tick of the runs.
 */
public class WorkshopOrderGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);

    /**
     * A golem connected to a board of its owner. The golem's storage is the links it was given.
     */
    private static Workshop connected(GameTestHelper helper, GolemEntity golem, ServerPlayer player) {
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        WorkshopLinkGameTests.addMat(helper, board, new BlockPos(2, 2, 2));
        return WorkshopBoards.at(level, board).orElseThrow();
    }

    /**
     * The order, open or finished: a delivered order leaves the open list for the history.
     */
    private static Order orderOf(ServerLevel level, UUID workshop, UUID order) {
        Workshop found = Workshops.of(level).get(workshop).orElseThrow();
        return found.order(order).or(() -> found.finishedOrder(order)).orElseThrow();
    }

    /**
     * Asserts the accounting invariant of the workshop, see {@link OrderAccounting#balanced}.
     */
    private static void assertBalanced(GameTestHelper helper, UUID workshop) {
        Workshop found = Workshops.of(helper.getLevel()).get(workshop).orElseThrow();
        helper.assertTrue(OrderAccounting.balanced(helper.getLevel(), found), "The orders should stay balanced, they are " + found.orders());
    }

    /**
     * Whole crafts only: an amount rounds up to the next whole craft, is at least one craft, and never exceeds the largest whole number of crafts
     * below the bound.
     */
    public static void amountRoundsToWholeCrafts(GameTestHelper helper) {
        helper.assertTrue(WorkshopOrders.amountFor(1, 4) == 4, "One item is one craft of four");
        helper.assertTrue(WorkshopOrders.amountFor(5, 4) == 8, "Five items round up to two crafts");
        helper.assertTrue(WorkshopOrders.amountFor(8, 4) == 8, "Eight items are two crafts exactly");
        helper.assertTrue(WorkshopOrders.amountFor(0, 4) == 4, "Nothing asked for is still one craft");
        helper.assertTrue(WorkshopOrders.amountFor(Integer.MAX_VALUE, 4) == 4096, "A huge amount is capped at the largest whole craft count, it is "
                + WorkshopOrders.amountFor(Integer.MAX_VALUE, 4));
        helper.assertTrue(WorkshopOrders.amountFor(10_000, 3) % 3 == 0, "The cap is a whole number of crafts too");
        helper.succeed();
    }

    /**
     * Placing needs a recipe the workshop knows, and the workshop keeps at most its order limit. The order goes to the end of the list.
     */
    public static void placingNeedsARecipeAndRoom(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = connected(helper, golem, player);
        UUID owner = player.getUUID();

        helper.assertTrue(WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.CAKE), 1, Optional.empty(), Optional.of(owner)).result()
                == WorkshopOrders.PlaceResult.NO_RECIPE, "A cake has no recipe here");

        WorkshopOrders.Placement torches = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 5, Optional.empty(), Optional.of(owner));
        helper.assertTrue(torches.result() == WorkshopOrders.PlaceResult.PLACED, "Torches have a recipe, the placement is " + torches.result());
        helper.assertTrue(torches.order().orElseThrow().amount() == 8, "Five torches round up to two crafts of four, it is " + torches.order());

        for (int placed = 1; placed < Workshop.MAX_ORDERS; placed++) {
            WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());
        }
        helper.assertTrue(WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty()).result()
                == WorkshopOrders.PlaceResult.FULL, "A workshop keeps at most its order limit");
        helper.assertTrue(Workshops.of(level).get(workshop.id()).orElseThrow().orders().get(0).id().equals(torches.order().orElseThrow().id()),
                "The first order stays first");
        helper.succeed();
    }

    /**
     * Moving an order to the top puts it first, cancelling removes it, and the others keep their order.
     */
    public static void moveToTopAndCancelKeepTheOthers(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        Workshop workshop = connected(helper, golem, WorkshopLinkGameTests.owner(helper, golem));
        UUID first = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty()).order().orElseThrow().id();
        UUID second = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 8, Optional.empty(), Optional.empty()).order().orElseThrow().id();
        UUID third = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 12, Optional.empty(), Optional.empty()).order().orElseThrow().id();

        WorkshopOrders.moveToTop(level, workshop.id(), third);
        helper.assertTrue(orders(level, workshop.id()).equals(List.of(third, first, second)), "The third order should be first, it is " + orders(level, workshop.id()));

        WorkshopOrders.cancel(level, workshop.id(), first);
        helper.assertTrue(orders(level, workshop.id()).equals(List.of(third, second)), "Cancelling keeps the others in order, it is " + orders(level, workshop.id()));
        helper.succeed();
    }

    private static List<UUID> orders(ServerLevel level, UUID workshop) {
        return Workshops.of(level).get(workshop).orElseThrow().orders().stream().map(Order::id).toList();
    }

    /**
     * The free amount is the amount minus what is delivered minus what the golems claim. A golem's open run claims its crafts for the order, and
     * the claim is released when the run ends.
     */
    public static void claimsTakeTheirShareOfTheFreeAmount(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = connected(helper, golem, player);
        UUID orderId = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 8, Optional.empty(), Optional.empty()).order().orElseThrow().id();
        Order order = orderOf(level, workshop.id(), orderId);

        golem.setCraftRun(new CraftRun(CraftStage.GATHER, new CraftPurpose.Order(orderId, helper.absolutePos(SORTED_POS)),
                WorkshopRecipes.sourceFor(level, golem).orElseThrow().recipe(), 2));
        helper.assertTrue(OrderAccounting.claimed(level, workshop, orderId) == 8, "Two crafts of four claim eight, they claim " + OrderAccounting.claimed(level, workshop, orderId));
        helper.assertTrue(OrderAccounting.free(level, workshop, order) == 0, "Nothing is free while the run claims all of it");
        assertBalanced(helper, workshop.id());

        golem.endCraftRun();
        helper.assertTrue(OrderAccounting.free(level, workshop, order) == 8, "Ending the run frees the amount again");
        helper.assertTrue(Workshops.of(level).claims(workshop.id()).isEmpty(), "No claim should be left after the run ends");
        helper.succeed();
    }

    /**
     * A golem that leaves its storage mid-run releases its claim: the order's free amount comes back, and the invariant holds at once.
     */
    public static void disconnectingReleasesTheClaim(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = connected(helper, golem, player);
        UUID orderId = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 8, Optional.empty(), Optional.empty()).order().orElseThrow().id();

        golem.setCraftRun(new CraftRun(CraftStage.GATHER, new CraftPurpose.Order(orderId, helper.absolutePos(SORTED_POS)),
                WorkshopRecipes.sourceFor(level, golem).orElseThrow().recipe(), 2));
        assertBalanced(helper, workshop.id());

        golem.leaveWorkshop();
        assertBalanced(helper, workshop.id());
        helper.assertTrue(OrderAccounting.claimed(level, workshop, orderId) == 0, "A golem that left no longer claims for the order");
        helper.assertTrue(OrderAccounting.free(level, workshop, orderOf(level, workshop.id(), orderId)) == 8, "The whole amount is free again");
        helper.succeed();
    }

    /**
     * Finished orders leave the open orders, so the workshop takes new ones after any number of finished orders. The finished ones are kept in a
     * history of sixteen at most, not in the open list.
     */
    public static void finishedOrdersLeaveTheOpenList(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        Workshop workshop = connected(helper, golem, WorkshopLinkGameTests.owner(helper, golem));

        for (int placed = 0; placed < Workshop.MAX_ORDERS + 6; placed++) {
            Optional<Order> order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty()).order();
            helper.assertTrue(order.isPresent(), "Order " + placed + " should place, the open list holds "
                    + Workshops.of(level).get(workshop.id()).orElseThrow().orders().size());
            OrderAccounting.recordDelivery(level, workshop.id(), order.get().id(), 4);
        }
        Workshop after = Workshops.of(level).get(workshop.id()).orElseThrow();
        helper.assertTrue(after.orders().isEmpty(), "Finished orders should leave the open list, it holds " + after.orders().size());
        helper.assertTrue(after.finished().size() == Workshop.FINISHED_KEPT, "The history keeps sixteen, it keeps " + after.finished().size());
        helper.succeed();
    }

    /**
     * The state of an order names its reason in a fixed order: finished, in progress, no golem, no storage, no recipe, no target, queued.
     */
    public static void stateNamesTheReason(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Order open = new Order(UUID.randomUUID(), new ItemStack(Items.TORCH), 8, 0, Optional.empty(), Optional.empty(), 0, false);
        Order done = new Order(UUID.randomUUID(), new ItemStack(Items.TORCH), 8, 8, Optional.empty(), Optional.empty(), 0, false);
        Workshop empty = Workshop.empty(UUID.randomUUID());

        helper.assertTrue(OrderAccounting.stateOf(level, empty, open) == OrderAccounting.State.NO_GOLEM, "An order without golems has no golem");
        helper.assertTrue(OrderAccounting.stateOf(level, empty, done) == OrderAccounting.State.FINISHED, "A delivered order is finished");
        helper.assertTrue(OrderAccounting.reasonKey(OrderAccounting.State.NO_GOLEM).equals("message.principiamagica.workshop.order.no_golem"),
                "The reason key is the state in lower case, it is " + OrderAccounting.reasonKey(OrderAccounting.State.NO_GOLEM));
        helper.succeed();
    }

    /**
     * Cancelling an order while its golem holds results in the pouch ends the run at once, and the results go back to storage as leftovers.
     */
    public static void cancelReturnsThePouchToStorage(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = connected(helper, golem, player);
        UUID orderId = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 8, Optional.empty(), Optional.empty()).order().orElseThrow().id();

        golem.setCraftRun(new CraftRun(CraftStage.DELIVER, new CraftPurpose.Order(orderId, helper.absolutePos(SORTED_POS)),
                WorkshopRecipes.sourceFor(level, golem).orElseThrow().recipe(), 0));
        CraftingGameTests.fillPouch(golem, Items.TORCH, 4);
        helper.assertTrue(golem.getCraftRun() != null, "The run holds the results in its pouch");

        WorkshopOrders.cancel(level, workshop.id(), orderId);
        helper.assertTrue(golem.getCraftRun() == null, "Cancelling ends the golem's run at once");
        helper.assertTrue(CraftingGameTests.countPouch(golem, Items.TORCH) == 4, "The results stay in the pouch until they are returned");

        helper.succeedWhen(() -> {
            helper.assertTrue(CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH) == 4, "The four torches should go back to the chest, it has "
                    + CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH));
            helper.assertTrue(CraftingGameTests.countPouch(golem, Items.TORCH) == 0, "The pouch should be empty once they are returned");
        });
    }

    /**
     * A golem that makes an order's torches delivers exactly the amount: the delivered count rises by what the chest accepted, and the invariant
     * holds at every tick of the run.
     */
    public static void orderRunDeliversExactlyTheAmount(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = connected(helper, golem, player);
        UUID orderId = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.TORCH), 6, Optional.empty(), Optional.of(player.getUUID())).order().orElseThrow().id();

        helper.succeedWhen(() -> {
            assertBalanced(helper, workshop.id());
            Order order = orderOf(level, workshop.id(), orderId);
            helper.assertTrue(order.finished(), "The order should be delivered, it has " + order.delivered() + " of " + order.amount());
            helper.assertTrue(CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH) == 8, "The chest should hold exactly the eight torches, it holds "
                    + CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH));
            helper.assertTrue(OrderAccounting.claimed(level, workshop, orderId) == 0, "Nothing should be claimed once the order is delivered");
        });
    }
}
