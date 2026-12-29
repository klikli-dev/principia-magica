// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopLookups;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSelection;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardSnapshots;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardSync;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardMenu;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Gametests of the order board's menu: the workshop is counted only while the menu is open, the menu ends out of reach, and the snapshot the
 * server sends is bounded and survives the network unchanged.
 */
public class WorkshopMenuGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);

    /**
     * A connected golem with its sorted chest and a board, and the owner standing next to the board.
     */
    private record Setup(ServerLevel level, ServerPlayer owner, Workshop workshop, BlockPos board) {
    }

    private static Setup setup(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, SORTED_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 0),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, SORTED_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(owner, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        Workshop workshop = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow();
        moveTo(helper, owner, 0.5, 1.5);
        return new Setup(level, owner, workshop, helper.absolutePos(BOARD_POS));
    }

    /**
     * Moves the player to the given offset from the board's corner, in the test's space.
     */
    private static void moveTo(GameTestHelper helper, ServerPlayer player, double dx, double dz) {
        Vec3 spot = helper.absoluteVec(new Vec3(BOARD_POS.getX() + dx, 2, BOARD_POS.getZ() + dz));
        player.teleportTo(helper.getLevel(), spot.x, spot.y, spot.z, Set.of(), 0F, 0F, false);
    }

    /**
     * The workshop is counted while its board's menu is open, and stops being counted when the menu closes.
     */
    public static void menuCountsTheWorkshopWhileOpen(GameTestHelper helper) {
        Setup setup = setup(helper);
        helper.assertTrue(!CraftableCounts.isOpen(setup.workshop().id()), "Nothing counts before the board is opened");

        OrderBoardMenu.open(setup.owner(), setup.board());
        helper.assertTrue(setup.owner().containerMenu instanceof OrderBoardMenu, "The board's menu is open");
        helper.assertTrue(CraftableCounts.isOpen(setup.workshop().id()), "The workshop is counted while the menu is open");

        setup.owner().closeContainer();
        helper.assertTrue(!CraftableCounts.isOpen(setup.workshop().id()), "Closing the menu stops the count");
        helper.succeed();
    }

    /**
     * The menu is valid while the player stands near the board, and not once the player is out of reach.
     */
    public static void menuEndsOutOfReach(GameTestHelper helper) {
        Setup setup = setup(helper);
        OrderBoardMenu.open(setup.owner(), setup.board());
        OrderBoardMenu menu = (OrderBoardMenu) setup.owner().containerMenu;
        helper.assertTrue(menu.stillValid(setup.owner()), "The menu is valid within reach");

        moveTo(helper, setup.owner(), 40.5, 40.5);
        helper.assertTrue(!menu.stillValid(setup.owner()), "The menu is not valid out of reach");
        setup.owner().closeContainer();
        helper.assertTrue(!CraftableCounts.isOpen(setup.workshop().id()), "Leaving the menu stops the count");
        helper.succeed();
    }

    /**
     * The snapshot lists are bounded, and the snapshot is the same after it goes over the network: the encoded form decodes to an equal snapshot.
     */
    public static void snapshotIsBoundedAndSurvivesTheNetwork(GameTestHelper helper) {
        Setup setup = setup(helper);
        WorkshopOrders.place(setup.level(), setup.workshop().id(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());

        WorkshopSnapshot snapshot = BoardSnapshots.rebuild(setup.level(), saved(setup)).snapshot();
        helper.assertTrue(snapshot.active().size() == 1, "The open order is listed, there are " + snapshot.active().size());
        helper.assertTrue(snapshot.active().size() <= WorkshopSnapshot.MAX_ACTIVE, "The open orders are bounded");
        helper.assertTrue(snapshot.craftables().size() <= WorkshopSnapshot.MAX_CRAFTABLES, "The craftables are bounded");
        helper.assertTrue(snapshot.standing().size() <= WorkshopSnapshot.MAX_STANDING, "The standing orders are bounded");
        helper.assertTrue(snapshot.info().linked().size() <= WorkshopSnapshot.MAX_LINKED, "The linked containers are bounded");

        boolean counted = snapshot.info().counted();
        helper.assertTrue(counted == CraftableCounts.hasCounts(setup.workshop().id()), "The snapshot says whether the stock is counted yet");
        helper.assertTrue(snapshot.craftables().stream().allMatch(row -> counted ? row.amount() >= 0 : row.amount() == -1),
                "Before the first count a craftable shows -1 (counting), never a zero");

        byte[] encoded = BoardSnapshots.encode(setup.level(), snapshot);
        RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.wrappedBuffer(encoded), setup.level().registryAccess());
        WorkshopSnapshot decoded = WorkshopSnapshot.STREAM_CODEC.decode(buf);
        helper.assertTrue(sameRows(decoded.active(), snapshot.active()), "The open orders survive the network");
        helper.assertTrue(Arrays.equals(encoded, BoardSnapshots.encode(setup.level(), decoded)),
                "The decoded snapshot encodes to the same bytes, so the viewers see no change");
        helper.succeed();
    }

    /**
     * An unchanged workshop gives the same snapshot bytes on every build, so a viewer is sent it once: the second build is not sent again, and a
     * change in the workshop is sent. Two viewers of the same workshop get the same shared build.
     */
    public static void unchangedBoardIsSentOnce(GameTestHelper helper) {
        Setup setup = setup(helper);
        WorkshopOrders.place(setup.level(), setup.workshop().id(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());

        BoardSnapshots.Built first = BoardSnapshots.rebuild(setup.level(), saved(setup));
        BoardSnapshots.Built second = BoardSnapshots.rebuild(setup.level(), saved(setup));
        helper.assertTrue(Arrays.equals(first.encoded(), second.encoded()), "Two builds of an unchanged workshop are equal");

        BoardSync sync = new BoardSync();
        helper.assertTrue(sync.update(first.encoded(), true), "The first build is sent");
        helper.assertTrue(!sync.update(second.encoded(), true), "The equal build is not sent again");
        helper.assertTrue(sync.update(second.encoded(), false), "A change of the owner flag is sent");

        WorkshopOrders.place(setup.level(), setup.workshop().id(), new ItemStack(Items.TORCH), 2, Optional.empty(), Optional.empty());
        BoardSnapshots.Built changed = BoardSnapshots.rebuild(setup.level(), saved(setup));
        helper.assertTrue(sync.update(changed.encoded(), false), "A changed workshop is sent");
        helper.succeed();
    }

    /**
     * A new order is in the next build at once, with the state the storage gives it, and a cancelled order is gone from the next build at once. A
     * build of an unchanged workshop is the copy it had.
     */
    public static void newAndCancelledOrdersShowAtOnce(GameTestHelper helper) {
        Setup setup = setup(helper);
        BoardSnapshots.Built empty = BoardSnapshots.rebuild(setup.level(), saved(setup));
        helper.assertTrue(BoardSnapshots.rebuild(setup.level(), saved(setup)) == empty, "An unchanged workshop gives the copy it had");

        WorkshopOrders.place(setup.level(), setup.workshop().id(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());
        Workshop placedWorkshop = saved(setup);
        Order placed = placedWorkshop.orders().get(0);
        WorkshopSnapshot withOrder = BoardSnapshots.rebuild(setup.level(), placedWorkshop).snapshot();
        helper.assertTrue(withOrder.active().size() == 1, "The new order is listed in the next build, there are " + withOrder.active().size());
        OrderAccounting.State expected = OrderAccounting.stateOf(new WorkshopLookups(setup.level()), placedWorkshop, placed);
        helper.assertTrue(withOrder.active().get(0).state() == expected,
                "The new order's state is the storage's: " + withOrder.active().get(0).state() + " against " + expected);

        WorkshopOrders.cancel(setup.level(), setup.workshop().id(), placed.id());
        WorkshopSnapshot cancelled = BoardSnapshots.rebuild(setup.level(), saved(setup)).snapshot();
        helper.assertTrue(cancelled.active().isEmpty(), "The cancelled order is gone from the next build");
        helper.succeed();
    }

    /**
     * The menu's path to the board: a new order shows in the cached snapshot within one snapshot interval, the period the menu sends at most. The
     * cache is held for that interval by design, see {@link BoardSnapshots}.
     */
    public static void cachedSnapshotShowsNewOrderWithinInterval(GameTestHelper helper) {
        Setup setup = setup(helper);
        WorkshopSnapshot before = BoardSnapshots.current(setup.level(), saved(setup)).snapshot();
        helper.assertTrue(before.active().isEmpty(), "No order is listed before the order is placed");

        WorkshopOrders.place(setup.level(), setup.workshop().id(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());
        helper.runAfterDelay(OrderBoardMenu.SNAPSHOT_INTERVAL, () -> {
            WorkshopSnapshot after = BoardSnapshots.current(setup.level(), saved(setup)).snapshot();
            helper.assertTrue(after.active().size() == 1, "The cached snapshot shows the new order within one interval, it lists " + after.active().size());
            helper.succeed();
        });
    }

    /**
     * An order to the player is marked in its row, and an ordinary order is not: the row carries the order's flag to the board.
     */
    public static void rowsMarkOrdersToPlayer(GameTestHelper helper) {
        Setup setup = setup(helper);
        WorkshopOrders.place(setup.level(), setup.workshop().id(), new ItemStack(Items.TORCH), 4, Optional.empty(), Optional.empty());
        WorkshopOrders.PlaceResult toPlayer = WorkshopOrders.placeToPlayer(setup.level(), setup.workshop().id(), new ItemStack(Items.TORCH), 2,
                setup.owner().getUUID()).result();
        helper.assertTrue(toPlayer == WorkshopOrders.PlaceResult.PLACED, "The order to the player is placed, it was " + toPlayer);

        List<WorkshopSnapshot.OrderRow> rows = BoardSnapshots.rebuild(setup.level(), saved(setup)).snapshot().active();
        helper.assertTrue(rows.size() == 2, "Both orders are listed, there are " + rows.size());
        helper.assertTrue(rows.stream().filter(WorkshopSnapshot.OrderRow::toPlayer).count() == 1,
                "Exactly one row is an order to the player");
        helper.assertTrue(rows.get(0).toPlayer() == false && rows.get(1).toPlayer(), "The order to the player is the second row, and only it is marked");
        helper.succeed();
    }

    /**
     * A finished order is no longer listed: only the open order is in the snapshot's active list. The order is finished the way a delivery finishes
     * it, by recording its full amount as delivered, which moves it out of the open orders.
     */
    public static void finishedOrderIsNotListed(GameTestHelper helper) {
        Setup setup = setup(helper);
        Order open = WorkshopOrders.place(setup.level(), setup.workshop().id(), new ItemStack(Items.TORCH), 4, Optional.empty(),
                Optional.empty()).order().orElseThrow();
        Order finished = WorkshopOrders.place(setup.level(), setup.workshop().id(), new ItemStack(Items.TORCH), 4, Optional.empty(),
                Optional.empty()).order().orElseThrow();
        OrderAccounting.recordDelivery(setup.level(), setup.workshop().id(), finished.id(), finished.amount());
        helper.assertTrue(saved(setup).finishedOrder(finished.id()).isPresent(), "The delivered order is in the finished history");
        helper.assertTrue(saved(setup).playerOrder(finished.id()).isEmpty(), "The delivered order left the open orders");

        List<WorkshopSnapshot.OrderRow> active = BoardSnapshots.rebuild(setup.level(), saved(setup)).snapshot().active();
        helper.assertTrue(active.size() == 1, "Only the open order is listed, there are " + active.size());
        helper.assertTrue(active.get(0).id().equals(open.id()), "The listed order is the open one");
        helper.succeed();
    }

    /**
     * Moving the third of three open orders to the top through the board's action reorders the next snapshot to third, first, second, and cancelling
     * the first through the board's action leaves third, second.
     */
    public static void moveToTopReordersTheList(GameTestHelper helper) {
        Setup setup = setup(helper);
        Order first = WorkshopOrders.place(setup.level(), setup.workshop().id(), new ItemStack(Items.TORCH), 4, Optional.empty(),
                Optional.empty()).order().orElseThrow();
        Order second = WorkshopOrders.place(setup.level(), setup.workshop().id(), new ItemStack(Items.TORCH), 4, Optional.empty(),
                Optional.empty()).order().orElseThrow();
        Order third = WorkshopOrders.place(setup.level(), setup.workshop().id(), new ItemStack(Items.TORCH), 4, Optional.empty(),
                Optional.empty()).order().orElseThrow();

        WorkshopBoardActions.Outcome moved = WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.moveToTop(third.id()));
        helper.assertTrue(moved == WorkshopBoardActions.Outcome.DONE, "Moving the third order to the top is done, it was " + moved);
        List<WorkshopSnapshot.OrderRow> active = BoardSnapshots.rebuild(setup.level(), saved(setup)).snapshot().active();
        helper.assertTrue(active.size() == 3, "All three orders are listed, there are " + active.size());
        helper.assertTrue(active.get(0).id().equals(third.id()) && active.get(1).id().equals(first.id()) && active.get(2).id().equals(second.id()),
                "The list is third, first, second after the move to the top");

        WorkshopBoardActions.Outcome cancelled = WorkshopBoardActions.apply(setup.owner(), setup.board(), WorkshopAction.cancelOrder(first.id()));
        helper.assertTrue(cancelled == WorkshopBoardActions.Outcome.DONE, "Cancelling the first order is done, it was " + cancelled);
        List<WorkshopSnapshot.OrderRow> remaining = BoardSnapshots.rebuild(setup.level(), saved(setup)).snapshot().active();
        helper.assertTrue(remaining.size() == 2, "Two orders are listed after the cancel, there are " + remaining.size());
        helper.assertTrue(remaining.get(0).id().equals(third.id()) && remaining.get(1).id().equals(second.id()),
                "The list is third, second after the cancel");
        helper.succeed();
    }

    /**
     * Two lists of order rows show the same orders: the same ids, the same item and count, and the same amounts, target, state and missing items.
     * The items are compared as the board compares them, by item and components, not by the stack's full equality.
     */
    private static boolean sameRows(List<WorkshopSnapshot.OrderRow> a, List<WorkshopSnapshot.OrderRow> b) {
        if (a.size() != b.size()) {
            return false;
        }

        for (int i = 0; i < a.size(); i++) {
            WorkshopSnapshot.OrderRow x = a.get(i);
            WorkshopSnapshot.OrderRow y = b.get(i);
            boolean sameMissing = x.missing().size() == y.missing().size();
            for (int m = 0; sameMissing && m < x.missing().size(); m++) {
                sameMissing = ItemStack.isSameItemSameComponents(x.missing().get(m), y.missing().get(m))
                        && x.missing().get(m).getCount() == y.missing().get(m).getCount();
            }
            if (!x.id().equals(y.id()) || !ItemStack.isSameItemSameComponents(x.result(), y.result()) || x.result().getCount() != y.result().getCount()
                    || x.amount() != y.amount() || x.delivered() != y.delivered() || !x.target().equals(y.target()) || x.state() != y.state()
                    || !sameMissing) {
                return false;
            }
        }
        return true;
    }

    /**
     * The parts of a workshop glow only for a player who holds its stylus in a hand. A stylus in the pack does not show them.
     */
    public static void selectionShowsOnlyForAStylusInAHand(GameTestHelper helper) {
        Setup setup = setup(helper);
        UUID id = setup.workshop().id();
        ItemStack stylus = new ItemStack(ItemRegistry.COPPER_STYLUS.get());
        stylus.set(DataComponentRegistry.STYLUS_WORKSHOP.get(), id);

        setup.owner().getInventory().setItem(5, stylus.copy());
        helper.assertTrue(!WorkshopSelection.holds(setup.owner(), id), "A selected stylus in the pack does not show the workshop");

        setup.owner().getInventory().setItem(5, ItemStack.EMPTY);
        setup.owner().setItemInHand(InteractionHand.OFF_HAND, stylus.copy());
        helper.assertTrue(WorkshopSelection.holds(setup.owner(), id), "A selected stylus in the off hand shows the workshop");

        setup.owner().setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        setup.owner().setItemInHand(InteractionHand.MAIN_HAND, stylus.copy());
        helper.assertTrue(WorkshopSelection.holds(setup.owner(), id), "A selected stylus in the main hand shows the workshop");

        helper.assertTrue(WorkshopSelection.holdsSelectedInHands(stylus, ItemStack.EMPTY), "The client's glow follows a selected stylus in a hand");
        helper.assertTrue(WorkshopSelection.holdsSelectedInHands(ItemStack.EMPTY, stylus.copy()), "The client's glow follows the off hand too");
        helper.assertTrue(!WorkshopSelection.holdsSelectedInHands(ItemStack.EMPTY, ItemStack.EMPTY), "Empty hands show no glow");
        helper.assertTrue(!WorkshopSelection.holdsSelectedInHands(new ItemStack(ItemRegistry.COPPER_STYLUS.get()), ItemStack.EMPTY),
                "A stylus with no workshop selected shows no glow");
        helper.succeed();
    }

    private static Workshop saved(Setup setup) {
        return Workshops.of(setup.level()).get(setup.workshop().id()).orElseThrow();
    }
}
