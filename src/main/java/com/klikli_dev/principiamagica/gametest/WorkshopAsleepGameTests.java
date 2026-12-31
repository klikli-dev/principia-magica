// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCache;
import com.klikli_dev.principiamagica.content.golem.workshop.CraftableKeeper;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSleep;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardBinding;
import com.klikli_dev.principiamagica.content.golem.workshop.board.BoardSnapshots;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardMenu;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of a workshop that is asleep: its board is in a chunk that is not loaded, so the saved workshop is all there is. The board shows the last
 * known craftables, takes an order for one of them, shows the order as asleep rather than as an alarm, refuses the changes that need a block, and the
 * order goes on once the workshop is loaded again. The unloaded board is simulated by saving it far outside the test area, as the other tests do.
 */
public class WorkshopAsleepGameTests {

    /**
     * A position far from the test area, in a chunk that is not loaded.
     */
    private static BlockPos far(GameTestHelper helper) {
        return helper.absolutePos(new BlockPos(4000, 2, 4000));
    }

    /**
     * Saves the workshop's board far away, so the workshop is asleep.
     */
    private static void sleep(ServerLevel level, UUID workshop, BlockPos far) {
        Workshops.of(level).update(workshop, current -> current.withBoard(Optional.of(GlobalPos.of(level.dimension(), far))));
    }

    /**
     * Saves the workshop's board at its place again, so the workshop is loaded.
     */
    private static void wake(ServerLevel level, UUID workshop, BlockPos board) {
        Workshops.of(level).update(workshop, current -> current.withBoard(Optional.of(GlobalPos.of(level.dimension(), board))));
    }

    /**
     * The asleep board shows the last known craftables with their counts, and the time they were known at.
     */
    public static void asleepBoardShowsCachedCounts(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        UUID id = scene.workshop().id();
        Workshops.of(scene.level()).cacheCraftables(id, 500L, List.of(new CraftableCache.Entry(new ItemStack(Items.TORCH), 1, 7)));
        sleep(scene.level(), id, far(helper));

        Workshop asleep = Workshops.of(scene.level()).get(id).orElseThrow();
        helper.assertTrue(WorkshopSleep.asleep(scene.level(), asleep), "A workshop whose board is not loaded is asleep");
        WorkshopSnapshot snapshot = BoardSnapshots.rebuild(scene.level(), asleep).snapshot();
        helper.assertTrue(snapshot.info().asleep(), "The snapshot says the workshop is asleep");
        helper.assertTrue(snapshot.info().countedAt() == 500L, "The counts are marked with the time they were known");
        helper.assertTrue(snapshot.craftables().stream().anyMatch(row -> row.result().is(Items.TORCH) && row.amount() == 7),
                "The last known count of the torch is shown");
        helper.succeed();
    }

    /**
     * A workshop whose board nobody opened keeps its craftables itself, so whoever leaves can still order from afar what it makes: the cache is filled
     * while the workshop is loaded, without a board open.
     */
    public static void keeperCountsAnUnopenedWorkshop(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID id = scene.workshop().id();
        BlockPos far = far(helper);
        GlobalPos farBoard = GlobalPos.of(level.dimension(), far);
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(CraftableCache.find(Workshops.of(level).cached(id), new ItemStack(Items.TORCH)).isPresent(),
                    "A loaded workshop whose board was never opened keeps the craftables it makes");
            sleep(level, id, far);
            WorkshopPortableGameTests.holdBound(scene, far, farBoard);
            WorkshopBoardActions.Outcome placed = WorkshopBoardActions.apply(scene.owner(), BoardAccess.carried(new BoardBinding(id, farBoard)),
                    WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 8, Optional.empty()));
            helper.assertTrue(placed == WorkshopBoardActions.Outcome.DONE, "An order from afar for a torch is accepted, it was " + placed);
            helper.succeed();
        });
    }

    /**
     * A loaded workshop that is counted again, and whose counts did not change, writes nothing: the kept copy is the same record, so its time stays. The
     * save is not checked here: a working workshop dirties it with its own deliveries, which is not the keeper.
     */
    public static void keeperWritesNothingWhenUnchanged(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID id = scene.workshop().id();
        helper.runAfterDelay(100, () -> {
            Workshops data = Workshops.of(level);
            helper.assertTrue(data.cached(id).isPresent(), "The workshop is counted once it is built");
            CraftableCache.Cached before = data.cached(id).orElseThrow();
            long counts = CraftableKeeper.counts();
            CraftableKeeper.changed(id);
            helper.runAfterDelay(40, () -> {
                helper.assertTrue(CraftableKeeper.counts() > counts, "The workshop is counted again after a change");
                helper.assertTrue(data.cached(id).orElseThrow() == before, "Counts that did not change are not written again, and keep their time");
                helper.succeed();
            });
        });
    }

    /**
     * An asleep workshop is not counted, so its saved list is not replaced by a shorter one: the list it kept stays whole.
     */
    public static void keeperKeepsFullListWhenAsleep(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID id = scene.workshop().id();
        Workshops.of(level).cacheCraftables(id, 1L, List.of(new CraftableCache.Entry(new ItemStack(Items.TORCH), 1, 0),
                new CraftableCache.Entry(new ItemStack(Items.STONE), 1, 0)));
        sleep(level, id, far(helper));
        helper.runAfterDelay(100, () -> {
            CraftableCache.Cached cached = Workshops.of(level).cached(id).orElseThrow();
            helper.assertTrue(cached.entries().size() == 2 && cached.asOf() == 1L,
                    "An asleep workshop keeps its whole list, it has " + cached.entries().size() + " entries");
            helper.succeed();
        });
    }

    /**
     * The cache is bounded, and it survives a save and a load with its times and counts.
     */
    public static void cacheIsBoundedAndSaved(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID id = scene.workshop().id();
        List<CraftableCache.Entry> many = new ArrayList<>();
        for (int index = 0; index < CraftableCache.MAX_ENTRIES + 36; index++) {
            many.add(new CraftableCache.Entry(new ItemStack(Items.TORCH), 1, index));
        }
        Workshops.of(level).cacheCraftables(id, 1L, many);
        helper.assertTrue(Workshops.of(level).cached(id).orElseThrow().entries().size() == CraftableCache.MAX_ENTRIES,
                "The cache keeps at most the bounded number of craftables");

        Tag saved = Workshops.CODEC.encodeStart(NbtOps.INSTANCE, Workshops.of(level)).getOrThrow();
        Workshops loaded = Workshops.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        CraftableCache.Cached back = loaded.cached(id).orElseThrow(() -> new AssertionError("The cache is not saved"));
        helper.assertTrue(back.asOf() == 1L, "The cache keeps the time it was counted at");
        helper.assertTrue(back.entries().size() == CraftableCache.MAX_ENTRIES, "The saved cache is bounded too");
        helper.assertTrue(back.entries().get(0).amount() == 0, "The saved counts are kept in order");
        helper.succeed();
    }

    /**
     * A storage member that is not in the level only puts the workshop to sleep when its last known spot is in a chunk that is not loaded. A golem
     * picked up and gone from a loaded spot, a member with no known spot, and a storage in another dimension do not.
     */
    public static void missingMembersSleepOnlyWhenTheyMayBeUnloaded(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        Workshop workshop = scene.workshop();
        Workshops workshops = Workshops.of(level);

        UUID picked = new UUID(16, 1);
        workshops.addMember(workshop.id(), picked);
        workshops.seen(workshop.id(), picked, helper.absolutePos(new BlockPos(2, 2, 2)));
        helper.assertTrue(!WorkshopSleep.golemMayBeAsleep(level, workshops.get(workshop.id()).orElseThrow()),
                "A golem gone from a loaded spot does not put the workshop to sleep");

        UUID unknown = new UUID(16, 2);
        workshops.addMember(workshop.id(), unknown);
        helper.assertTrue(!WorkshopSleep.golemMayBeAsleep(level, workshops.get(workshop.id()).orElseThrow()),
                "A member with no known spot does not put the workshop to sleep");

        UUID far = new UUID(16, 3);
        workshops.addMember(workshop.id(), far);
        workshops.seen(workshop.id(), far, far(helper));
        helper.assertTrue(WorkshopSleep.golemMayBeAsleep(level, workshops.get(workshop.id()).orElseThrow()),
                "A member last seen in an unloaded chunk may be asleep");

        UUID elsewhere = new UUID(16, 4);
        Workshop otherWorkshop = Workshop.empty(new UUID(16, 5)).withBoard(Optional.of(GlobalPos.of(Level.NETHER, scene.board())));
        workshops.put(otherWorkshop);
        workshops.addMember(otherWorkshop.id(), elsewhere);
        workshops.seen(otherWorkshop.id(), elsewhere, far(helper));
        helper.assertTrue(!WorkshopSleep.golemMayBeAsleep(level, workshops.get(otherWorkshop.id()).orElseThrow()),
                "A workshop in another dimension is not asleep in this one");
        workshops.remove(otherWorkshop.id());
        helper.succeed();
    }

    /**
     * A chunk that is still in memory but no longer entity-ticking, as one the server has not yet unloaded after the player went away, is asleep: its
     * golems do not tick, so the board must not show the workshop awake. Both the board's chunk and a golem's last spot are such a chunk.
     */
    public static void loadedButNotTickingIsAsleep(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID id = scene.workshop().id();
        BlockPos far = far(helper);
        // Loaded, but no player is near: the chunk is in memory and does not tick
        level.getChunk(far.getX() >> 4, far.getZ() >> 4);
        helper.assertTrue(level.hasChunkAt(far) && !level.isPositionEntityTicking(far), "The chunk is loaded but does not tick");

        sleep(level, id, far);
        helper.assertTrue(WorkshopSleep.asleep(level, Workshops.of(level).get(id).orElseThrow()),
                "A workshop whose board is in a loaded chunk that does not tick is asleep");

        wake(level, id, scene.board());
        UUID golem = new UUID(17, 1);
        Workshops workshops = Workshops.of(level);
        workshops.addMember(id, golem);
        workshops.seen(id, golem, far);
        helper.assertTrue(WorkshopSleep.golemMayBeAsleep(level, workshops.get(id).orElseThrow()),
                "A golem last seen in a loaded chunk that does not tick may be asleep");
        helper.succeed();
    }

    /**
     * What a sleep can explain: an unloaded part explains any waiting state, a possibly unloaded golem only the states a golem causes, and an awake
     * workshop explains nothing. So a far golem does not turn a full container into a sleep.
     */
    public static void sleepExplainsOnlyWhatAPartCanCause(GameTestHelper helper) {
        WorkshopSleep.Sleep golemOnly = new WorkshopSleep.Sleep(false, true);
        WorkshopSleep.Sleep partOnly = new WorkshopSleep.Sleep(true, false);
        helper.assertTrue(golemOnly.explains(OrderAccounting.State.NO_GOLEM), "A possibly unloaded golem explains a missing golem");
        helper.assertTrue(!golemOnly.explains(OrderAccounting.State.NO_ROOM), "A far golem does not explain a container with no room");
        helper.assertTrue(!golemOnly.explains(OrderAccounting.State.NO_ACCEPTOR), "A far golem does not explain a container that takes no item");
        helper.assertTrue(partOnly.explains(OrderAccounting.State.NO_ROOM), "An unloaded part explains any waiting state");
        helper.assertTrue(!new WorkshopSleep.Sleep(false, false).explains(OrderAccounting.State.NO_GOLEM), "An awake workshop explains nothing");
        helper.succeed();
    }

    /**
     * Counts that did not change, copied into new stacks, do not mark the save dirty: the comparison is by item, components and numbers.
     */
    public static void unchangedCountsDoNotDirtyTheSave(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        Workshops data = Workshops.of(scene.level());
        UUID id = scene.workshop().id();
        data.cacheCraftables(id, 1L, List.of(new CraftableCache.Entry(new ItemStack(Items.TORCH), 1, 3)));
        data.setDirty(false);

        data.cacheCraftables(id, 2L, List.of(new CraftableCache.Entry(new ItemStack(Items.TORCH), 1, 3)));
        helper.assertTrue(!data.isDirty(), "The same counts, in new stacks, do not dirty the save");

        data.cacheCraftables(id, 3L, List.of(new CraftableCache.Entry(new ItemStack(Items.TORCH), 1, 4)));
        helper.assertTrue(data.isDirty(), "A changed count does dirty the save");
        helper.succeed();
    }

    /**
     * An order copied into a new stack, with the same content, does not change the workshop: the save is not rewritten and the golems not woken.
     */
    public static void copiedOrderDoesNotDirtyTheSave(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        Workshops data = Workshops.of(scene.level());
        UUID id = scene.workshop().id();
        UUID orderId = new UUID(12, 1);
        Workshop base = data.get(id).orElseThrow();
        data.put(base.withOrders(List.of(new Order(orderId, new ItemStack(Items.TORCH), 4, 0, Optional.empty(), Optional.empty(), 0L, false))));
        data.setDirty(false);

        data.put(base.withOrders(List.of(new Order(orderId, new ItemStack(Items.TORCH), 4, 0, Optional.empty(), Optional.empty(), 0L, false))));
        helper.assertTrue(!data.isDirty(), "An equal order, in a new stack, does not dirty the save");
        helper.succeed();
    }

    /**
     * An order for a cached craftable is accepted while the workshop is asleep, and its state is asleep, not an alarm such as no golem.
     */
    public static void asleepOrderIsAcceptedAndCalm(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID id = scene.workshop().id();
        BlockPos far = far(helper);
        GlobalPos farBoard = GlobalPos.of(level.dimension(), far);
        // The torch is made by the loaded golem's tablet; the stone by nothing loaded, so only the cache can say what it makes
        Workshops.of(level).cacheCraftables(id, 1L, List.of(new CraftableCache.Entry(new ItemStack(Items.TORCH), 1, 0),
                new CraftableCache.Entry(new ItemStack(Items.STONE), 1, 0)));
        sleep(level, id, far);
        WorkshopPortableGameTests.holdBound(scene, far, farBoard);
        BoardAccess carried = BoardAccess.carried(new BoardBinding(id, farBoard));

        helper.assertTrue(WorkshopBoardActions.apply(scene.owner(), carried, WorkshopAction.placeOrder(new ItemStack(Items.STONE), 1, Optional.empty()))
                == WorkshopBoardActions.Outcome.DONE, "An order for a cached craftable that no loaded golem makes is accepted while asleep");
        helper.assertTrue(WorkshopBoardActions.apply(scene.owner(), carried, WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 4, Optional.empty()))
                == WorkshopBoardActions.Outcome.DONE, "An order for a cached craftable is accepted while asleep");
        helper.assertTrue(WorkshopBoardActions.apply(scene.owner(), carried, WorkshopAction.placeOrder(new ItemStack(Items.DIRT), 1, Optional.empty()))
                == WorkshopBoardActions.Outcome.ASLEEP, "A craftable that was never counted is refused while asleep, and the refusal says it is the sleep");

        List<WorkshopOrders.Active> active = WorkshopOrders.active(level, Workshops.of(level).get(id).orElseThrow());
        helper.assertTrue(active.size() == 2, "Both orders are open while asleep");
        helper.assertTrue(active.stream().allMatch(order -> order.state() == OrderAccounting.State.ASLEEP),
                "The orders show as asleep, not as alarms, while part of the workshop is not loaded, but were " + active.get(0).state());

        wake(level, id, scene.board());
        helper.assertTrue(!WorkshopSleep.asleep(level, Workshops.of(level).get(id).orElseThrow()), "A workshop whose board is loaded again is awake");
        List<WorkshopOrders.Active> awake = WorkshopOrders.active(level, Workshops.of(level).get(id).orElseThrow());
        helper.assertTrue(awake.size() == 2, "The orders are kept on load, none vanishes");
        helper.assertTrue(awake.stream().noneMatch(order -> order.state() == OrderAccounting.State.ASLEEP),
                "Once loaded, no order shows as asleep any more, but states were " + awake.get(0).state() + " and " + awake.get(1).state());
        helper.succeed();
    }

    /**
     * An action that changes a machine or a seal through its block is refused while the block is not loaded, and says so.
     */
    public static void blockActionRefusedWhileUnloaded(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID id = scene.workshop().id();
        BlockPos far = far(helper);
        GlobalPos farBoard = GlobalPos.of(level.dimension(), far);
        sleep(level, id, far);
        WorkshopPortableGameTests.holdBound(scene, far, farBoard);

        helper.assertTrue(WorkshopBoardActions.apply(scene.owner(), BoardAccess.carried(new BoardBinding(id, farBoard)),
                        WorkshopAction.clearMachine(far)) == WorkshopBoardActions.Outcome.UNLOADED,
                "A machine that is not loaded cannot be changed");
        helper.succeed();
    }

    /**
     * A stack dragged from JEI selects the craftable the workshop makes, and only that: a craftable is found with its stack of one, and an item the
     * workshop does not make is not selected. The drop itself orders nothing, which the order tests show.
     */
    public static void jeiDropSelectsOnlyMadeCraftables(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID id = scene.workshop().id();
        Workshops.of(level).cacheCraftables(id, 1L, List.of(new CraftableCache.Entry(new ItemStack(Items.TORCH), 1, 3)));
        sleep(level, id, far(helper));
        WorkshopSnapshot snapshot = BoardSnapshots.rebuild(level, Workshops.of(level).get(id).orElseThrow()).snapshot();

        Optional<ItemStack> torch = WorkshopSnapshot.craftable(snapshot, new ItemStack(Items.TORCH, 16));
        helper.assertTrue(torch.isPresent() && torch.get().is(Items.TORCH) && torch.get().getCount() == 1,
                "A dragged torch selects the torch craftable, as one stack");
        helper.assertTrue(WorkshopSnapshot.craftable(snapshot, new ItemStack(Items.DIRT)).isEmpty(),
                "A dragged item the workshop does not make selects nothing");
        helper.assertTrue(WorkshopSnapshot.craftable(snapshot, ItemStack.EMPTY).isEmpty(), "An empty drop selects nothing");
        helper.succeed();
    }

    /**
     * An open board of an asleep workshop shows an order placed while it is open, within one snapshot interval: the server's copy the menu sends is
     * rebuilt on its own, so the board does not wait for the player to reopen it.
     */
    public static void asleepOpenBoardShowsNewOrder(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID id = scene.workshop().id();
        BlockPos far = far(helper);
        GlobalPos farBoard = GlobalPos.of(level.dimension(), far);
        sleep(level, id, far);
        WorkshopPortableGameTests.holdBound(scene, far, farBoard);
        OrderBoardMenu.openCarried(scene.owner(), new BoardBinding(id, farBoard));
        helper.assertTrue(scene.owner().containerMenu instanceof OrderBoardMenu, "The asleep board's screen is open");

        helper.assertTrue(BoardSnapshots.current(level, Workshops.of(level).get(id).orElseThrow()).snapshot().active().isEmpty(),
                "No order is listed before the order is placed");
        WorkshopOrders.PlaceResult placed = WorkshopOrders.placeToPlayer(level, id, new ItemStack(Items.TORCH), 4, scene.owner().getUUID()).result();
        helper.assertTrue(placed == WorkshopOrders.PlaceResult.PLACED, "The asleep workshop takes the order, it was " + placed);

        helper.runAfterDelay(OrderBoardMenu.SNAPSHOT_INTERVAL, () -> {
            int listed = BoardSnapshots.current(level, Workshops.of(level).get(id).orElseThrow()).snapshot().active().size();
            helper.assertTrue(listed == 1, "The asleep board's next snapshot lists the new order, it lists " + listed);
            helper.assertTrue(scene.owner().containerMenu instanceof OrderBoardMenu, "The asleep board's screen stays open");
            helper.succeed();
        });
    }

    /**
     * The carried board of an asleep workshop stays open while the item is carried, and closes when it leaves the inventory.
     */
    public static void menuOfSleepingBoardStaysOpen(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID id = scene.workshop().id();
        BlockPos far = far(helper);
        GlobalPos farBoard = GlobalPos.of(level.dimension(), far);
        sleep(level, id, far);
        WorkshopPortableGameTests.holdBound(scene, far, farBoard);

        OrderBoardMenu.openCarried(scene.owner(), new BoardBinding(id, farBoard));
        helper.assertTrue(scene.owner().containerMenu instanceof OrderBoardMenu, "The asleep board's screen opens for the carried item");
        helper.assertTrue(((OrderBoardMenu) scene.owner().containerMenu).stillValid(scene.owner()), "The asleep board's screen stays valid");

        scene.owner().setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        OrderBoardMenu.tickMenus(List.of(scene.owner()), false);
        helper.assertTrue(!(scene.owner().containerMenu instanceof OrderBoardMenu), "The screen closes when the item leaves");
        helper.succeed();
    }

    /**
     * A board broken while its screen is open refuses the carried item at once, and the screen closes at the next tick.
     */
    public static void brokenBoardClosesOpenScreen(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID id = scene.workshop().id();
        BlockPos board = scene.board();
        GlobalPos globalBoard = GlobalPos.of(level.dimension(), board);
        WorkshopPortableGameTests.holdBound(scene, board, globalBoard);
        BoardBinding binding = new BoardBinding(id, globalBoard);
        OrderBoardMenu.openCarried(scene.owner(), binding);
        helper.assertTrue(scene.owner().containerMenu instanceof OrderBoardMenu, "The screen is open before the board breaks");

        level.setBlock(board, Blocks.AIR.defaultBlockState(), 3);
        helper.assertTrue(BoardAccess.carried(binding).refusal(scene.owner()).isPresent(), "A broken board refuses the carried item");
        OrderBoardMenu.tickMenus(List.of(scene.owner()), false);
        helper.assertTrue(!(scene.owner().containerMenu instanceof OrderBoardMenu), "The screen closes when its board is broken");
        helper.succeed();
    }

    /**
     * An order placed while asleep is carried out once the workshop loads: a golem makes the torch and it is delivered.
     */
    public static void asleepOrderIsCarriedOutOnLoad(GameTestHelper helper) {
        WorkshopPortableGameTests.Scene scene = WorkshopPortableGameTests.scene(helper);
        ServerLevel level = scene.level();
        UUID id = scene.workshop().id();
        BlockPos far = far(helper);
        GlobalPos farBoard = GlobalPos.of(level.dimension(), far);
        Workshops.of(level).cacheCraftables(id, 1L, List.of(new CraftableCache.Entry(new ItemStack(Items.TORCH), 1, 0)));
        sleep(level, id, far);
        WorkshopPortableGameTests.holdBound(scene, far, farBoard);
        WorkshopBoardActions.apply(scene.owner(), BoardAccess.carried(new BoardBinding(id, farBoard)),
                WorkshopAction.placeOrder(new ItemStack(Items.TORCH), 1, Optional.empty()));

        helper.runAfterDelay(1, () -> wake(level, id, scene.board()));
        helper.runAfterDelay(600, () -> {
            Workshop loaded = Workshops.of(level).get(id).orElseThrow();
            helper.assertTrue(loaded.orders().isEmpty() && !loaded.finished().isEmpty(), "The asleep order is carried out once the workshop loads");
            helper.succeed();
        });
    }
}
