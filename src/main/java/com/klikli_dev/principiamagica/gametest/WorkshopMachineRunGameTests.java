// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopAction;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Gametests of the machine runs of a workshop's golems, with a real furnace: a golem gathers the sand of whole crafts, feeds the furnace, and collects
 * the glass for the order. The accounting invariant and the conservation of the items hold at every tick.
 */
public class WorkshopMachineRunGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    static final BlockPos CHEST_POS = new BlockPos(4, 2, 0);
    static final BlockPos FURNACE_POS = new BlockPos(6, 2, 0);
    static final BlockPos SECOND_FURNACE_POS = new BlockPos(6, 2, 2);
    private static final Identifier FURNACE = Identifier.fromNamespaceAndPath("minecraft", "furnace");

    /**
     * Two sand make one glass in a furnace, and the recipe names the given time limit in seconds, if any.
     */
    static MachineRecipe glassRecipe(Optional<Integer> timeLimit) {
        return new MachineRecipe(FURNACE, List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 2)),
                new ItemStack(Items.GLASS), timeLimit, Optional.empty());
    }

    private static ItemStack glassTablet(GameTestHelper helper, Optional<Integer> timeLimit) {
        ItemStack tablet = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        helper.assertTrue(RecipeTabletItem.writeMachine(tablet, glassRecipe(timeLimit)), "The machine recipe is valid and written");
        return tablet;
    }

    /**
     * A tablet of the glass as the vanilla furnace makes it: one sand, one glass. A recipe that names two sand for one glass would make the furnace
     * produce more glass than the batch owes, and that surplus is not counted.
     */
    static ItemStack vanillaGlassTablet(GameTestHelper helper) {
        ItemStack tablet = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        MachineRecipe vanilla = new MachineRecipe(FURNACE, List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 1)),
                new ItemStack(Items.GLASS), Optional.empty(), Optional.empty());
        helper.assertTrue(RecipeTabletItem.writeMachine(tablet, vanilla), "The vanilla glass recipe is valid and written");
        return tablet;
    }

    /**
     * The golem connected to the board of its owner, the furnace marked as a machine of the workshop, and the furnace fuelled with coal.
     */
    static Workshop workshopWithFurnace(GameTestHelper helper, GolemEntity golem, ServerPlayer player) {
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopMachineGameTests.placeFurnace(helper, FURNACE_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(FURNACE_POS), golem) == WorkshopBoards.PartResult.LINKED,
                "The furnace is marked as a machine of the workshop");
        return WorkshopBoards.at(level, board).orElseThrow();
    }

    /**
     * Clears the batches left at the furnaces by an earlier test: the test areas are reused and the workshops' data is kept, so a batch that a failed
     * test left would sit at the same position.
     */
    static void clearMachines(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (BlockPos pos : List.of(FURNACE_POS, SECOND_FURNACE_POS)) {
            GlobalPos machine = GlobalPos.of(level.dimension(), helper.absolutePos(pos));
            Workshops.of(level).removeBatch(machine);
            MachineBatches.unreserve(machine);
        }
    }

    /**
     * What the golem, its pouch and the furnace hold now, for the message of a failed check.
     */
    private static String stateOf(GameTestHelper helper, GolemEntity golem) {
        return "golem run=" + golem.getCraftRun() + ", pouch sand=" + CraftingGameTests.countPouch(golem, Items.SAND)
                + ", pouch glass=" + CraftingGameTests.countPouch(golem, Items.GLASS) + ", furnace=" + furnace(helper).getItem(0)
                + " / " + furnace(helper).getItem(1) + " / " + furnace(helper).getItem(2);
    }

    /**
     * @return the furnace's contents for a message, or "none" if no furnace block entity is there
     */
    static String furnaceOrNull(GameTestHelper helper) {
        if (helper.getLevel().getBlockEntity(helper.absolutePos(FURNACE_POS)) instanceof AbstractFurnaceBlockEntity found) {
            return found.getItem(0) + " / " + found.getItem(1) + " / " + found.getItem(2);
        }
        return "none";
    }

    static AbstractFurnaceBlockEntity furnace(GameTestHelper helper) {
        return (AbstractFurnaceBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(FURNACE_POS));
    }

    /**
     * The order, open or finished: a delivered order leaves the open list for the history.
     */
    private static Order orderOf(ServerLevel level, UUID workshop, UUID order) {
        Workshop found = Workshops.of(level).get(workshop).orElseThrow();
        return found.order(order).or(() -> found.finishedOrder(order)).orElseThrow();
    }

    /**
     * The accounting invariant at this tick, and the conservation of the items: the sand the furnace and the workshop hold never grows, and the glass
     * never grows past the order's amount.
     */
    private static void assertConserved(GameTestHelper helper, UUID workshop, GolemEntity golem, int sandAtStart, int glassAtMost) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(OrderAccounting.balanced(level, Workshops.of(level).get(workshop).orElseThrow()), "The accounting balances at every tick");
        int sand = CraftingGameTests.countIn(helper, CHEST_POS, Items.SAND) + CraftingGameTests.countPouch(golem, Items.SAND)
                + furnace(helper).getItem(0).getCount();
        helper.assertTrue(sand <= sandAtStart, "No sand appears out of nothing, the workshop holds " + sand + " of " + sandAtStart);
        int glass = CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS) + CraftingGameTests.countPouch(golem, Items.GLASS)
                + furnace(helper).getItem(2).getCount();
        helper.assertTrue(glass <= glassAtMost, "No more glass than the order asks for, there are " + glass + " (chest "
                + CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS) + ", pouch " + CraftingGameTests.countPouch(golem, Items.GLASS)
                + ", furnace " + furnace(helper).getItem(2).getCount() + ", sand chest " + CraftingGameTests.countIn(helper, CHEST_POS, Items.SAND)
                + ", sand pouch " + CraftingGameTests.countPouch(golem, Items.SAND) + ", sand furnace " + furnace(helper).getItem(0).getCount()
                + ", machine here " + Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), helper.absolutePos(FURNACE_POS))) + ")");
    }

    /**
     * A golem gathers the sand of one whole craft and the next, feeds the furnace with them as one batch, and the furnace makes the glass the golem
     * collects and delivers to the chest. The order is finished, and the accounting and the items hold at every tick.
     */
    public static void machineRunDeliversAnOrderEndToEnd(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, vanillaGlassTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();

        helper.onEachTick(() -> assertConserved(helper, workshop.id(), golem, 2, 2));
        helper.succeedWhen(() -> {
            helper.assertTrue(orderOf(level, workshop.id(), order).finished(), "The order should be finished, it is " + orderOf(level, workshop.id(), order)
                    + "; " + stateOf(helper, golem) + "; batches " + Workshops.of(level).allBatches());
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS) == 2, "Two glass should be delivered to the chest, it has "
                    + CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS));
            helper.assertTrue(Workshops.of(level).batchesOf(workshop.id()).isEmpty(), "No batch of the workshop should be left once the glass is collected");
        });
    }

    /**
     * A batch whose machine gives no output waits far beyond the former 60 second limit with its claim kept: nothing fails, nothing is cancelled.
     * Breaking or clearing it frees its claim at once, takes the inputs the machine gives back out, and reports what stays inside.
     */
    public static void waitingBatchIsClearedAndFreesItsClaim(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, glassTablet(helper, Optional.empty()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        // No fuel: the batch waits in the furnace and never gets output
        BlockPos furnace = helper.absolutePos(FURNACE_POS);
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 1, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();
        GlobalPos key = GlobalPos.of(level.dimension(), furnace);

        // 1400 ticks are 70 seconds, beyond the former 60 second default limit
        helper.runAfterDelay(1400, () -> {
            Optional<MachineBatch> batch = Workshops.of(level).batchAt(key);
            helper.assertTrue(batch.isPresent(), "The batch still waits in the furnace, it is " + batch + "; " + stateOf(helper, golem));
            helper.assertTrue(MachineBatches.claimedForOrder(level, workshop.id(), order) == 1, "The waiting batch still claims its glass");
            helper.assertTrue(furnace(helper).getItem(0).getCount() == 2, "The two sand should be in the furnace, it has " + furnace(helper).getItem(0));
            helper.assertTrue(OrderAccounting.stateOf(level, Workshops.of(level).get(workshop.id()).orElseThrow(),
                    orderOf(level, workshop.id(), order)) == OrderAccounting.State.PROCESSING, "The order shows the waiting batch as processing");

            MachineBatches.Cleared cleared = MachineBatches.clear(level, furnace, player).orElseThrow();
            helper.assertTrue(cleared.inputsTaken() == 2 && cleared.resultsTaken() == 0 && cleared.staysInside() == 0,
                    "Clearing takes the two sand out, it reports " + cleared);
            helper.assertTrue(Workshops.of(level).batchAt(key).isEmpty(), "A cleared batch is gone");
            helper.assertTrue(MachineBatches.claimedForOrder(level, workshop.id(), order) == 0, "A cleared batch frees its claim");
            helper.assertTrue(OrderAccounting.balanced(level, Workshops.of(level).get(workshop.id()).orElseThrow()), "The accounting balances after the clear");
            helper.assertTrue(player.getInventory().countItem(Items.SAND) == 2, "The player has the two sand taken out");
            int sand = player.getInventory().countItem(Items.SAND) + CraftingGameTests.countIn(helper, CHEST_POS, Items.SAND)
                    + CraftingGameTests.countPouch(golem, Items.SAND) + furnace(helper).getItem(0).getCount() + furnace(helper).getItem(2).getCount();
            helper.assertTrue(sand == 2 && player.getInventory().countItem(Items.GLASS) == 0,
                    "The two sand are conserved in the player's inventory and the furnace is empty, there are " + sand);
            helper.succeed();
        });
    }

    /**
     * A batch that really runs, a golem's order fed to the furnace while it cooks, is cleared through the board by the owner in reach. The sand the
     * furnace still holds and the glass in its output leave the furnace, and nothing else changes: the player's inventory is full, so everything taken
     * is dropped at the player, and what left the furnace is exactly what lies at the player's feet. The batch is gone and its claim is freed.
     */
    public static void runningBatchIsClearedThroughTheBoardAndConserved(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, vanillaGlassTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos machine = helper.absolutePos(FURNACE_POS);
        GlobalPos key = GlobalPos.of(level.dimension(), machine);
        boolean[] cleared = {false};

        helper.onEachTick(() -> {
            if (cleared[0]) {
                return;
            }
            Optional<MachineBatch> batch = Workshops.of(level).batchAt(key);
            if (batch.isEmpty() || furnace(helper).getItem(0).isEmpty()) {
                return;
            }
            cleared[0] = true;
            Vec3 near = helper.absoluteVec(new Vec3(BOARD_POS.getX() + 0.5, 2, BOARD_POS.getZ() + 1.5));
            player.teleportTo(level, near.x, near.y, near.z, Set.of(), 0F, 0F, false);
            // Creative players void what does not fit, as vanilla does, so the overflow is checked for a survival player
            player.setGameMode(GameType.SURVIVAL);
            for (int slot = 0; slot < 36; slot++) {
                player.getInventory().setItem(slot, new ItemStack(Items.STONE, 64));
            }

            int sandInFurnace = furnace(helper).getItem(0).getCount();
            int glassInFurnace = furnace(helper).getItem(2).getCount();
            int sandInChestBefore = CraftingGameTests.countIn(helper, CHEST_POS, Items.SAND);
            int sandHeld = heldOrDropped(level, player, Items.SAND);
            int glassHeld = heldOrDropped(level, player, Items.GLASS);
            helper.assertTrue(WorkshopBoardActions.apply(player, board, WorkshopAction.clearMachine(machine)) == WorkshopBoardActions.Outcome.DONE,
                    "The owner in reach clears the running batch");
            int sandTaken = sandInFurnace - furnace(helper).getItem(0).getCount();
            int glassTaken = glassInFurnace - furnace(helper).getItem(2).getCount();
            helper.assertTrue(sandTaken > 0, "The batch takes sand out of the furnace, it took " + sandTaken + " of " + sandInFurnace);
            helper.assertTrue(furnace(helper).getItem(0).isEmpty(), "The furnace's input is empty after the clear, it holds " + furnace(helper).getItem(0));
            helper.assertTrue(heldOrDropped(level, player, Items.SAND) - sandHeld == sandTaken,
                    "Every sand taken out is with the player, in the full inventory or at its feet: " + sandTaken + " taken, chest before "
                            + sandInChestBefore + " now " + CraftingGameTests.countIn(helper, CHEST_POS, Items.SAND) + ", held before " + sandHeld
                            + " after " + heldOrDropped(level, player, Items.SAND) + ", inventory " + player.getInventory().countItem(Items.SAND)
                            + ", items on the ground " + level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(player.position(), 40, 40, 40)).stream()
                            .map(entity -> entity.getItem().toString()).toList() + ", pouch sand " + CraftingGameTests.countPouch(golem, Items.SAND)
                            + ", furnace sand now " + furnace(helper).getItem(0).getCount() + ", player " + player.position() + " item " + player.getEyePosition());
            helper.assertTrue(heldOrDropped(level, player, Items.GLASS) - glassHeld == glassTaken,
                    "Every glass taken out is with the player, in the full inventory or at its feet: " + glassTaken + " taken");
            helper.assertTrue(player.getInventory().countItem(Items.SAND) == 0 && player.getInventory().countItem(Items.GLASS) == 0,
                    "The full inventory takes no sand or glass, the overflow is dropped");
            helper.assertTrue(Workshops.of(level).batchAt(key).isEmpty(), "The cleared batch is gone");
            helper.assertTrue(MachineBatches.claimedForOrder(level, workshop.id(), order) == 0, "A cleared batch frees its claim");
            helper.assertTrue(OrderAccounting.balanced(level, Workshops.of(level).get(workshop.id()).orElseThrow()),
                    "The accounting balances after the clear");
        });
        helper.succeedWhen(() -> helper.assertTrue(cleared[0], "The batch should run with sand in the furnace to be cleared, it is "
                + Workshops.of(level).batchAt(key) + "; " + stateOf(helper, golem)));
    }

    /**
     * What the player holds of an item, in the inventory and dropped on the ground within reach of the player.
     */
    private static int heldOrDropped(ServerLevel level, ServerPlayer player, Item item) {
        int dropped = level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(player.position(), 12, 12, 12), entity -> entity.getItem().is(item))
                .stream().mapToInt(entity -> entity.getItem().getCount()).sum();
        return player.getInventory().countItem(item) + dropped;
    }

    /**
     * A batch that owes two glass and sees one glass in the furnace does not hand it out: the golems wait until the output holds what the batch owes,
     * or it is full, or the output has not grown for the partial wait time. Nothing walks to the furnace for one glass.
     */
    public static void partlyFinishedBatchIsCollectedWhenNothingElseStarts(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 4));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, glassTablet(helper, Optional.empty()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        GlobalPos machine = GlobalPos.of(level.dimension(), helper.absolutePos(FURNACE_POS));
        Workshops.of(level).putBatch(MachineBatch.started(workshop.id(), machine, new CraftPurpose.Stock(BlockPos.ZERO), glassRecipe(Optional.empty()), 2, 0));
        furnace(helper).setItem(2, new ItemStack(Items.GLASS, 1));

        helper.succeedWhen(() -> {
            helper.assertTrue(furnace(helper).getItem(2).isEmpty(), "With nothing else to start, the idle golem collects the one glass, the furnace holds "
                    + furnace(helper).getItem(2));
            helper.assertTrue(Workshops.of(level).batchAt(machine).map(MachineBatch::claim).orElse(-1) == 1,
                    "The batch owes one glass more after the collect, it is " + Workshops.of(level).batchAt(machine));
        });
    }

    /**
     * A batch whose output holds what it owes is collected before a golem starts another run, even while an order waits for the golem: the first run
     * of the order starts only after the furnace's output is empty.
     */
    public static void finishedBatchIsCollectedBeforeAnotherRunStarts(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, vanillaGlassTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        // The second furnace is free, so the order's run can start while the first furnace still holds the finished batch
        WorkshopMachineGameTests.placeFurnace(helper, SECOND_FURNACE_POS);
        helper.assertTrue(WorkshopBoards.togglePart(player, level, helper.absolutePos(BOARD_POS), helper.absolutePos(SECOND_FURNACE_POS), golem)
                == WorkshopBoards.PartResult.LINKED, "The second furnace is marked as a machine of the workshop");
        ((AbstractFurnaceBlockEntity) level.getBlockEntity(helper.absolutePos(SECOND_FURNACE_POS))).setItem(1, new ItemStack(Items.COAL, 8));
        GlobalPos machine = GlobalPos.of(level.dimension(), helper.absolutePos(FURNACE_POS));
        Workshops.of(level).putBatch(MachineBatch.started(workshop.id(), machine, new CraftPurpose.Stock(BlockPos.ZERO), glassRecipe(Optional.empty()), 2, 0));
        furnace(helper).setItem(2, new ItemStack(Items.GLASS, 2));
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 1, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();

        boolean[] ordered = {false};
        helper.onEachTick(() -> {
            boolean orderRun = golem.getCraftRun() != null && golem.getCraftRun().purpose() instanceof CraftPurpose.Order run && run.order().equals(order);
            if (orderRun && !ordered[0]) {
                ordered[0] = true;
                helper.assertTrue(furnace(helper).getItem(2).isEmpty(), "The finished batch is collected before the order's run starts, the furnace holds "
                        + furnace(helper).getItem(2));
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(ordered[0], "The order's run should start");
            helper.assertTrue(orderOf(level, workshop.id(), order).finished(), "The order should be finished, it is " + orderOf(level, workshop.id(), order));
        });
    }

    /**
     * The glass a furnace holds before any order is an old output: a golem empties it into storage before it feeds the furnace, and the order gets
     * only the glass the batch makes. The storage ends with the three old glass and the two new ones, the furnace's output is empty.
     */
    public static void oldOutputIsEmptiedBeforeAnyBatch(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, vanillaGlassTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        furnace(helper).setItem(2, new ItemStack(Items.GLASS, 3));
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();

        helper.onEachTick(() -> assertConserved(helper, workshop.id(), golem, 2, 5));
        helper.succeedWhen(() -> {
            helper.assertTrue(orderOf(level, workshop.id(), order).finished(), "The order should be finished, it is " + orderOf(level, workshop.id(), order)
                    + "; " + stateOf(helper, golem));
            helper.assertTrue(furnace(helper).getItem(2).isEmpty(), "The old glass leaves the furnace before it is fed, it holds "
                    + furnace(helper).getItem(2));
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS) == 5, "Three old and two new glass are in storage, it has "
                    + CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS));
        });
    }

    /**
     * Two furnaces are marked, the first with a foreign cobblestone in its input, so it takes no sand. The free machine is the second one: a machine
     * that takes no craft now is not chosen, whatever its place in the workshop.
     */
    public static void freeMachineSkipsAMachineThatTakesNoCraft(GameTestHelper helper) {
        clearMachines(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopMachineGameTests.placeFurnace(helper, FURNACE_POS);
        WorkshopMachineGameTests.placeFurnace(helper, SECOND_FURNACE_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), glassTablet(helper, Optional.empty()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(FURNACE_POS), golem) == WorkshopBoards.PartResult.LINKED,
                "The first furnace is marked");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(SECOND_FURNACE_POS), golem) == WorkshopBoards.PartResult.LINKED,
                "The second furnace is marked");
        furnace(helper).setItem(0, new ItemStack(Items.COBBLESTONE, 1));
        Workshop workshop = WorkshopBoards.at(level, board).orElseThrow();

        Optional<BlockPos> free = MachineBatches.freeMachine(level, workshop, glassRecipe(Optional.empty()), golem.getUUID());
        helper.assertTrue(free.equals(Optional.of(helper.absolutePos(SECOND_FURNACE_POS))),
                "Only the second furnace takes sand now, the free machine is " + free);

        // The second furnace is reserved by another golem: the first golem finds no free machine now
        GolemEntity other = CraftingGameTests.craftingGolem(helper, new BlockPos(1, 2, 0), List.of(), glassTablet(helper, Optional.empty()));
        MachineBatches.reserve(level, helper.absolutePos(SECOND_FURNACE_POS), other.getUUID());
        helper.assertTrue(MachineBatches.freeMachine(level, workshop, glassRecipe(Optional.empty()), golem.getUUID()).isEmpty(),
                "A machine another golem reserved is not free for this golem");
        helper.succeed();
    }

    /**
     * A player with reach of the board clears the batch of a machine: the inputs the batch put in go to the player, the batch ends and frees its
     * claim, and a by-product in the output stays where it is. A player out of reach changes nothing.
     */
    public static void clearIsAPlayersActionWithReach(GameTestHelper helper) {
        clearMachines(helper);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopMachineGameTests.placeFurnace(helper, FURNACE_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        BlockPos machine = helper.absolutePos(FURNACE_POS);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), glassTablet(helper, Optional.empty()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, machine, golem) == WorkshopBoards.PartResult.LINKED, "The furnace is marked");
        Workshop workshop = WorkshopBoards.at(level, board).orElseThrow();
        Workshops.of(level).putBatch(MachineBatch.started(workshop.id(), GlobalPos.of(level.dimension(), machine),
                new CraftPurpose.Stock(BlockPos.ZERO), glassRecipe(Optional.empty()), 1, 0));
        furnace(helper).setItem(0, new ItemStack(Items.SAND, 2));
        furnace(helper).setItem(2, new ItemStack(Items.COBBLESTONE, 1));

        Vec3 far = helper.absoluteVec(new Vec3(40.5, 2, 40.5));
        player.teleportTo(level, far.x, far.y, far.z, Set.of(), 0F, 0F, false);
        helper.assertTrue(WorkshopBoardActions.apply(player, board, WorkshopAction.clearMachine(machine)) == WorkshopBoardActions.Outcome.NO_BOARD,
                "A player out of reach of the board clears nothing");
        helper.assertTrue(Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), machine)).isPresent(), "The batch is still there");

        Vec3 near = helper.absoluteVec(new Vec3(BOARD_POS.getX() + 0.5, 2, BOARD_POS.getZ() + 1.5));
        player.teleportTo(level, near.x, near.y, near.z, Set.of(), 0F, 0F, false);
        helper.assertTrue(WorkshopBoardActions.apply(player, board, WorkshopAction.clearMachine(machine)) == WorkshopBoardActions.Outcome.DONE,
                "A player in reach clears the batch");
        helper.assertTrue(player.getInventory().countItem(Items.SAND) == 2, "The two sand the batch put in go to the player, the player has "
                + player.getInventory().countItem(Items.SAND));
        helper.assertTrue(furnace(helper).getItem(0).isEmpty(), "The furnace's input is empty after the clear");
        helper.assertTrue(player.getInventory().countItem(Items.COBBLESTONE) == 0 && furnace(helper).getItem(2).getCount() == 1,
                "A by-product stays in the machine, it holds " + furnace(helper).getItem(2));
        helper.assertTrue(Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), machine)).isEmpty(), "The cleared batch is gone");
        helper.succeed();
    }

    /**
     * Clearing a machine also removes a golem's reservation on it and the interruption backoff of its recipe: after the machine was interrupted once,
     * another golem holds it reserved, and a clear frees it for a third golem at once, with its recipe no longer cooling down.
     */
    public static void clearRemovesReservationAndInterruptionBackoff(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        MachineRecipe limited = glassRecipe(Optional.of(1));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, glassTablet(helper, Optional.of(1)));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        BlockPos machine = helper.absolutePos(FURNACE_POS);
        GlobalPos key = GlobalPos.of(level.dimension(), machine);
        // A batch that has run over its one-second limit: the next poll interrupts it and backs the recipe off on this machine
        Workshops.of(level).putBatch(MachineBatch.started(workshop.id(), key, new CraftPurpose.Stock(BlockPos.ZERO), limited, 1)
                .withLoadedTicks(20L));
        GolemEntity other = WorkshopLinkGameTests.golem(helper, new BlockPos(1, 2, 0));
        GolemEntity third = WorkshopLinkGameTests.golem(helper, new BlockPos(2, 2, 0));
        boolean[] acted = {false};

        helper.onEachTick(() -> {
            if (acted[0] || !MachineBatches.coolingDown(level, machine, limited)) {
                return;
            }
            acted[0] = true;
            helper.assertTrue(Workshops.of(level).batchAt(key).isEmpty(), "The interrupted batch has ended");
            MachineBatches.reserve(level, machine, other.getUUID());
            helper.assertTrue(MachineBatches.reservedByOther(level, key, third.getUUID()), "Another golem holds the machine reserved");
            Workshops.of(level).putBatch(MachineBatch.started(workshop.id(), key, new CraftPurpose.Stock(BlockPos.ZERO), limited, 1));
            helper.assertTrue(MachineBatches.clear(level, machine, player).isPresent(), "The batch in the machine is cleared");
            helper.assertTrue(Workshops.of(level).batchAt(key).isEmpty(), "The cleared batch is gone");
            helper.assertTrue(!MachineBatches.reservedByOther(level, key, third.getUUID()), "Clearing removes the other golem's reservation");
            helper.assertTrue(!MachineBatches.coolingDown(level, machine, limited), "Clearing removes the recipe's interruption backoff");
            helper.succeed();
        });
    }

    /**
     * The tablet names two sand for one glass, but the furnace makes one glass per sand: the furnace makes two more glass than the batch owes. The order
     * gets exactly the two glass it asked for, the surplus goes to storage, and the order's delivered count never counts the surplus.
     */
    public static void orderGetsExactlyItsGlassWhenTheFurnaceMakesMore(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 4));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, glassTablet(helper, Optional.empty()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();

        helper.onEachTick(() -> assertConserved(helper, workshop.id(), golem, 4, 4));
        helper.succeedWhen(() -> {
            Order done = orderOf(level, workshop.id(), order);
            helper.assertTrue(done.finished(), "The order should be finished, it is " + done + "; " + stateOf(helper, golem));
            helper.assertTrue(done.delivered() == 2, "Only the two glass the order owes are recorded as delivered, it is " + done);
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS) == 2,
                    "The surplus glass goes to storage, the chest holds " + CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS));
            helper.assertTrue(CraftingGameTests.countPouch(golem, Items.GLASS) == 0, "The pouch keeps no glass");
        });
    }

    /**
     * A golem gathers the sand of its craft, and then the furnace takes no sand: a foreign dirt blocks its input. After about 10 seconds without a free
     * machine the golem ends its run, and the sand goes back to storage, so the golem can do other work.
     */
    public static void blockedMachineEndsTheRunAfterTenSeconds(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS, Items.SAND}, 0), new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, vanillaGlassTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 1, Optional.empty(), Optional.of(player.getUUID()));
        long[] blockedAt = {-1L};

        helper.onEachTick(() -> {
            if (blockedAt[0] < 0 && golem.getCraftRun() != null && golem.getCraftRun().stage() == CraftStage.CRAFT) {
                furnace(helper).setItem(0, new ItemStack(Items.DIRT, 1));
                blockedAt[0] = level.getGameTime();
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(blockedAt[0] >= 0, "The golem should gather its sand first");
            helper.assertTrue(level.getGameTime() - blockedAt[0] >= MachineBatches.NO_MACHINE_TICKS, "The golem waits about ten seconds before it gives up");
            helper.assertTrue(golem.getCraftRun() == null, "After about ten seconds without a machine the run ends, it is " + golem.getCraftRun());
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.SAND) == 2, "The sand goes back to storage, the chest holds "
                    + CraftingGameTests.countIn(helper, CHEST_POS, Items.SAND));
            helper.assertTrue(Workshops.of(level).batchesOf(workshop.id()).isEmpty(), "No batch is started");
        });
    }

    /**
     * The accounting and the items at this tick, over every furnace given and every golem given, and the chest: the sand never grows, the glass never
     * grows past the order's amount. A dead golem's pouch is not counted, its items are dropped into the world, so only the upper bounds hold.
     */
    private static void assertConservedAcross(GameTestHelper helper, UUID workshop, int sandAtStart, int glassAtMost, List<GolemEntity> golems,
                                              BlockPos... furnaces) {
        ServerLevel level = helper.getLevel();
        helper.assertTrue(OrderAccounting.balanced(level, Workshops.of(level).get(workshop).orElseThrow()), "The accounting balances at every tick");
        int sand = CraftingGameTests.countIn(helper, CHEST_POS, Items.SAND);
        int glass = CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS);
        for (GolemEntity golem : golems) {
            if (golem.isAlive()) {
                sand += CraftingGameTests.countPouch(golem, Items.SAND);
                glass += CraftingGameTests.countPouch(golem, Items.GLASS);
            }
        }
        for (BlockPos furnace : furnaces) {
            AbstractFurnaceBlockEntity machine = (AbstractFurnaceBlockEntity) level.getBlockEntity(helper.absolutePos(furnace));
            sand += machine.getItem(0).getCount();
            glass += machine.getItem(2).getCount();
        }
        int sandNow = sand;
        int glassNow = glass;
        helper.assertTrue(sandNow <= sandAtStart, "No sand appears out of nothing, the workshop holds " + sandNow + " of " + sandAtStart);
        helper.assertTrue(glassNow <= glassAtMost, "No more glass than the orders ask for, there are " + glassNow + " of " + glassAtMost);
    }

    /**
     * A second furnace, marked as a machine of the workshop, with coal in its fuel slot.
     */
    static void addSecondFurnace(GameTestHelper helper, ServerPlayer player, GolemEntity golem) {
        WorkshopMachineGameTests.placeFurnace(helper, SECOND_FURNACE_POS);
        ServerLevel level = helper.getLevel();
        helper.assertTrue(WorkshopBoards.togglePart(player, level, helper.absolutePos(BOARD_POS), helper.absolutePos(SECOND_FURNACE_POS), golem)
                == WorkshopBoards.PartResult.LINKED, "The second furnace is marked as a machine of the workshop");
        ((AbstractFurnaceBlockEntity) level.getBlockEntity(helper.absolutePos(SECOND_FURNACE_POS))).setItem(1, new ItemStack(Items.COAL, 8));
    }

    /**
     * One golem, two furnaces, one tablet: two orders of two glass each. The golem feeds the second furnace while the first still runs, so both
     * batches run at the same time at least once. The orders are finished, and nothing is lost or made at any tick.
     */
    public static void oneGolemTwoFurnacesRunBothAtOnce(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 4));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, vanillaGlassTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        addSecondFurnace(helper, player, golem);
        furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        UUID first = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();
        UUID second = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();

        boolean[] bothRan = {false};
        helper.onEachTick(() -> {
            assertConservedAcross(helper, workshop.id(), 4, 4, List.of(golem), FURNACE_POS, SECOND_FURNACE_POS);
            if (Workshops.of(level).batchesOf(workshop.id()).size() == 2) {
                bothRan[0] = true;
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(bothRan[0], "Both batches should run at the same time at least once");
            helper.assertTrue(orderOf(level, workshop.id(), first).finished() && orderOf(level, workshop.id(), second).finished(),
                    "Both orders should be finished");
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS) == 4, "Four glass are delivered, the chest holds "
                    + CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS));
            helper.assertTrue(Workshops.of(level).batchesOf(workshop.id()).isEmpty(), "No batch should be left");
        });
    }

    /**
     * Two golems on one furnace, and one order of two glass: the golems share the work, the order is finished, and nothing is lost or made at any tick.
     */
    public static void twoGolemsShareOneFurnace(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, vanillaGlassTablet(helper));
        GolemEntity other = CraftingGameTests.craftingGolem(helper, new BlockPos(1, 2, 0), links, vanillaGlassTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem, other);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, helper.absolutePos(BOARD_POS), other) == WorkshopBoards.ConnectResult.CONNECTED,
                "The second golem connects to the board");
        furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();

        helper.onEachTick(() -> assertConservedAcross(helper, workshop.id(), 2, 2, List.of(golem, other), FURNACE_POS));
        helper.succeedWhen(() -> {
            helper.assertTrue(orderOf(level, workshop.id(), order).finished(), "The order should be finished, it is " + orderOf(level, workshop.id(), order));
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS) == 2, "Two glass are delivered, the chest holds "
                    + CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS));
            helper.assertTrue(Workshops.of(level).batchesOf(workshop.id()).isEmpty(), "No batch should be left");
        });
    }

    /**
     * A golem that dies after it has fed the furnace takes its batch with it: another golem of the workshop collects the glass and delivers it. The
     * order is finished, and nothing is lost or made at any tick.
     */
    public static void anotherGolemCollectsAfterOneDies(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, vanillaGlassTablet(helper));
        GolemEntity other = CraftingGameTests.craftingGolem(helper, new BlockPos(1, 2, 0), links, vanillaGlassTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem, other);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, helper.absolutePos(BOARD_POS), other) == WorkshopBoards.ConnectResult.CONNECTED,
                "The second golem connects to the board");
        furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();

        boolean[] killed = {false};
        helper.onEachTick(() -> {
            if (!killed[0] && !Workshops.of(level).batchesOf(workshop.id()).isEmpty() && golem.isAlive()) {
                killed[0] = true;
                golem.kill(level);
            }
            assertConservedAcross(helper, workshop.id(), 2, 2, List.of(golem, other), FURNACE_POS);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(killed[0], "The first golem should feed the furnace and die");
            helper.assertTrue(orderOf(level, workshop.id(), order).finished(), "The order should be finished, it is " + orderOf(level, workshop.id(), order));
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS) == 2, "Two glass are delivered, the chest holds "
                    + CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS));
            helper.assertTrue(Workshops.of(level).batchesOf(workshop.id()).isEmpty(), "No batch should be left");
        });
    }

    /**
     * No fuel, in a machine that can take fuel: the batch waits far beyond the former 60 second limit, the order stays open and processing, and
     * nothing fails. Once the fuel is added the furnace makes the glass and the order is finished. Nothing is lost or made at any tick.
     */
    public static void waitsForFuelAndRecoversWhenFuelIsAdded(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, glassTablet(helper, Optional.empty()));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 1, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();
        GlobalPos key = GlobalPos.of(level.dimension(), helper.absolutePos(FURNACE_POS));

        boolean[] waited = {false};
        // 1300 ticks are 65 seconds, beyond the former 60 second default limit
        helper.runAfterDelay(1300, () -> {
            Optional<MachineBatch> batch = Workshops.of(level).batchAt(key);
            helper.assertTrue(batch.isPresent() && batch.get().claim() == 1,
                    "The batch still waits without fuel, it is " + batch + "; " + stateOf(helper, golem));
            OrderAccounting.State shown = OrderAccounting.stateOf(level, Workshops.of(level).get(workshop.id()).orElseThrow(),
                    orderOf(level, workshop.id(), order));
            helper.assertTrue(shown == OrderAccounting.State.PROCESSING, "A waiting batch is shown as processing, it is " + shown);
            helper.assertTrue(!orderOf(level, workshop.id(), order).finished(), "The order is still open without fuel");
            waited[0] = true;
            furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        });
        helper.onEachTick(() -> assertConservedAcross(helper, workshop.id(), 2, 1, List.of(golem), FURNACE_POS));
        helper.succeedWhen(() -> {
            helper.assertTrue(waited[0], "The batch should wait without fuel");
            helper.assertTrue(orderOf(level, workshop.id(), order).finished(), "The order should be finished after the fuel arrives, it is "
                    + orderOf(level, workshop.id(), order) + "; " + stateOf(helper, golem));
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS) == 1, "One glass is delivered, the chest holds "
                    + CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS));
        });
    }

    /**
     * The machine counts of the order board's Jade lines put the one marked machine in one group at a time: making while it has a batch, with or
     * without fuel, and in none when it has no batch.
     */
    public static void machineCountsPutEachMachineInOneGroup(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Workshop workshop = waitingWorkshop(helper).workshop();
        MachineBatch waiting = waitingBatch(helper, workshop);
        expectCounts(helper, level, workshop, 1, 1);
        // A running batch counts as making, with or without fuel
        furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        expectCounts(helper, level, workshop, 1, 1);
        furnace(helper).setItem(1, ItemStack.EMPTY);
        furnace(helper).setItem(0, new ItemStack(Items.SAND, 1));
        Workshops.of(level).putBatch(waiting.withLoadedTicks(2));
        expectCounts(helper, level, workshop, 1, 1);
        Workshops.of(level).removeBatch(GlobalPos.of(level.dimension(), helper.absolutePos(FURNACE_POS)));
        expectCounts(helper, level, workshop, 1, 0);
        helper.succeed();
    }

    private static void expectCounts(GameTestHelper helper, ServerLevel level, Workshop workshop, int marked, int making) {
        MachineCounts counts = MachineCounts.of(level, Workshops.of(level).get(workshop.id()).orElseThrow());
        helper.assertTrue(counts.equals(new MachineCounts(marked, making)),
                "The counts should be " + marked + " marked, " + making + " making, they are " + counts);
    }

    /** The floor, the sorted chest, and a golem with a glass tablet, as the machine count test needs them. */
    private static GolemEntity golemOf(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        return CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, glassTablet(helper, Optional.empty()));
    }

    /** The golem, its owner, and its workshop with the furnace marked in it, see {@link #golemOf}. */
    private record Waiting(GolemEntity golem, ServerPlayer player, Workshop workshop) {
    }

    private static Waiting waitingWorkshop(GameTestHelper helper) {
        GolemEntity golem = golemOf(helper);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        return new Waiting(golem, player, workshopWithFurnace(helper, golem, player));
    }

    /** A batch of the furnace that waits without output. */
    private static MachineBatch waitingBatch(GameTestHelper helper, Workshop workshop) {
        GlobalPos key = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(FURNACE_POS));
        MachineBatch waiting = MachineBatch.started(workshop.id(), key,
                new CraftPurpose.Order(UUID.randomUUID(), helper.absolutePos(CHEST_POS)), WorkshopMachineFlowGameTests.vanillaGlass(), 1)
                .withLoadedTicks(1);
        Workshops.of(helper.getLevel()).putBatch(waiting);
        return waiting;
    }

    /**
     * The order is cancelled while its batch runs: the batch's glass is not lost. It goes to storage as leftovers, the batch and the golem's run end, and
     * the chest holds both glass at the end.
     */
    public static void orderCancelledWhileTheBatchRuns(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, vanillaGlassTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();
        GlobalPos key = GlobalPos.of(level.dimension(), helper.absolutePos(FURNACE_POS));

        boolean[] cancelled = {false};
        helper.onEachTick(() -> {
            if (!cancelled[0] && Workshops.of(level).batchAt(key).isPresent()) {
                cancelled[0] = true;
                WorkshopOrders.cancel(level, workshop.id(), order);
            }
            assertConservedAcross(helper, workshop.id(), 2, 2, List.of(golem), FURNACE_POS);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(cancelled[0], "The batch should run before the cancel");
            helper.assertTrue(Workshops.of(level).batchesOf(workshop.id()).isEmpty(), "The batch ends with its order");
            helper.assertTrue(golem.getCraftRun() == null, "The golem's run ends, it is " + golem.getCraftRun());
            helper.assertTrue(furnace(helper).getItem(2).isEmpty(), "The furnace's output is emptied, it holds " + furnace(helper).getItem(2));
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS) == 2, "The glass the batch made goes to storage, the chest holds "
                    + CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS));
        });
    }

    /**
     * The order is cancelled while the golem gathers its sand: the sand the pouch holds goes back to storage, the run ends, and no batch is started. The
     * sand is the same at every tick: none is lost or made.
     */
    public static void orderCancelledWhileGathering(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS, Items.SAND}, 0), new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, vanillaGlassTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();

        boolean[] cancelled = {false};
        helper.onEachTick(() -> {
            CraftRun run = golem.getCraftRun();
            if (!cancelled[0] && run != null && run.stage() == CraftStage.GATHER && CraftingGameTests.countPouch(golem, Items.SAND) > 0) {
                cancelled[0] = true;
                WorkshopOrders.cancel(level, workshop.id(), order);
            }
            assertConservedAcross(helper, workshop.id(), 2, 2, List.of(golem), FURNACE_POS);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(cancelled[0], "The golem should carry sand while it gathers");
            helper.assertTrue(golem.getCraftRun() == null, "The golem's run ends with the order, it is " + golem.getCraftRun());
            helper.assertTrue(Workshops.of(level).batchesOf(workshop.id()).isEmpty(), "No batch is started for a cancelled order");
            helper.assertTrue(CraftingGameTests.countPouch(golem, Items.SAND) == 0, "The pouch gives its sand back");
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.SAND) + furnace(helper).getItem(0).getCount() == 2,
                    "Both sand are in storage or the furnace, the chest holds " + CraftingGameTests.countIn(helper, CHEST_POS, Items.SAND));
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS) == 0, "No glass is made for a cancelled order");
        });
    }

    /**
     * The order is cancelled while the golem carries the glass of its batch: the glass goes to storage as leftovers, nothing is delivered to the
     * cancelled order, and the run ends. Nothing is lost or made at any tick.
     */
    public static void orderCancelledWhileCarryingResults(GameTestHelper helper) {
        clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), new ItemStack(Items.SAND, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, vanillaGlassTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = workshopWithFurnace(helper, golem, player);
        furnace(helper).setItem(1, new ItemStack(Items.COAL, 8));
        UUID order = WorkshopOrders.place(level, workshop.id(), new ItemStack(Items.GLASS), 2, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();

        boolean[] cancelled = {false};
        helper.onEachTick(() -> {
            if (!cancelled[0] && CraftingGameTests.countPouch(golem, Items.GLASS) > 0) {
                cancelled[0] = true;
                WorkshopOrders.cancel(level, workshop.id(), order);
            }
            assertConservedAcross(helper, workshop.id(), 2, 2, List.of(golem), FURNACE_POS);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(cancelled[0], "The golem should carry glass before the cancel");
            helper.assertTrue(golem.getCraftRun() == null, "The golem's run ends, it is " + golem.getCraftRun());
            helper.assertTrue(Workshops.of(level).batchesOf(workshop.id()).isEmpty(), "No batch should be left");
            helper.assertTrue(CraftingGameTests.countPouch(golem, Items.GLASS) == 0, "The pouch gives its glass back");
            helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS) == 2, "Both glass the batch made go to storage, the chest holds "
                    + CraftingGameTests.countIn(helper, CHEST_POS, Items.GLASS));
        });
    }

    /**
     * A batch saves its seen output and its progress, and reads them back as they were: the output before the start is seen but not progress, new
     * output is progress, and what the batch saw is kept through a save.
     */
    public static void batchKeepsItsProgressThroughSave(GameTestHelper helper) {
        MachineRecipe recipe = glassRecipe(Optional.empty());
        GlobalPos machine = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(FURNACE_POS));
        MachineBatch started = MachineBatch.started(UUID.randomUUID(), machine,
                new CraftPurpose.Stock(BlockPos.ZERO), recipe, 1, 3);
        MachineBatch polled = started.polled(20, 3).polled(40, 3);
        helper.assertTrue(polled.seen() == 3, "The output before the start is seen, not progress, it is " + polled);
        helper.assertTrue(polled.progressAt() == 0, "Without new output the progress stays at the start, it is " + polled);

        MachineBatch resumed = polled.polled(60, 4);
        helper.assertTrue(resumed.progressAt() == 60, "New output is progress, it is " + resumed);

        MachineBatch back = MachineBatch.CODEC.parse(NbtOps.INSTANCE,
                MachineBatch.CODEC.encodeStart(NbtOps.INSTANCE, polled).getOrThrow()).getOrThrow();
        helper.assertTrue(back.equals(polled) && back.seen() == 3 && back.progressAt() == 0,
                "A batch saves and loads as it was, it is " + back);
        helper.succeed();
    }

    /**
     * A time limit's timer runs on loaded time and survives a save and load: a batch saved halfway through its five-second limit still has 40 ticks
     * left, reaches the limit 100 ticks of loaded time after it started, and a new result restarts the timer, which also survives a save.
     */
    public static void timerKeepsItsProgressThroughSave(GameTestHelper helper) {
        MachineRecipe limited = glassRecipe(Optional.of(5));
        GlobalPos machine = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(FURNACE_POS));
        MachineBatch started = MachineBatch.started(UUID.randomUUID(), machine, new CraftPurpose.Stock(BlockPos.ZERO), limited, 1, 0);
        MachineBatch halfway = started.polled(60, 0);
        helper.assertTrue(!MachineBatches.limitExceeded(halfway), "A batch halfway through its limit is not interrupted yet");
        MachineBatch back = MachineBatch.CODEC.parse(NbtOps.INSTANCE,
                MachineBatch.CODEC.encodeStart(NbtOps.INSTANCE, halfway).getOrThrow()).getOrThrow();
        helper.assertTrue(back.loadedTicks() == 60 && back.progressAt() == 0,
                "The loaded time and progress survive the save, it is " + back);
        helper.assertTrue(!MachineBatches.limitExceeded(back), "The timer continues after the load instead of starting over");
        helper.assertTrue(!MachineBatches.limitExceeded(back.withLoadedTicks(80)), "80 loaded ticks are still within the five-second limit");
        helper.assertTrue(MachineBatches.limitExceeded(back.withLoadedTicks(100)), "100 loaded ticks exceed the five-second limit");

        MachineBatch progressed = back.polled(80, 1);
        helper.assertTrue(progressed.progressAt() == 80, "A new result moves the progress to now, it is " + progressed.progressAt());
        MachineBatch progressedBack = MachineBatch.CODEC.parse(NbtOps.INSTANCE,
                MachineBatch.CODEC.encodeStart(NbtOps.INSTANCE, progressed).getOrThrow()).getOrThrow();
        helper.assertTrue(progressedBack.progressAt() == 80 && !MachineBatches.limitExceeded(progressedBack.withLoadedTicks(160)),
                "The restarted timer survives a save too, it is " + progressedBack);
        helper.succeed();
    }

    /**
     * Old saves of a stuck batch load waiting: the batch keeps its recipe's limit, its loaded time and progress start anew, and the limit is checked
     * again from zero. An old running batch keeps its progress, and a recipe without a limit waits forever.
     */
    public static void legacyStuckBatchLoadsAsWaitingWithFreshTimer(GameTestHelper helper) {
        MachineRecipe limited = glassRecipe(Optional.of(5));
        GlobalPos machine = GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(FURNACE_POS));
        MachineBatch old = MachineBatch.started(UUID.randomUUID(), machine, new CraftPurpose.Stock(BlockPos.ZERO), limited, 1, 0);
        MachineBatch beyond = old.polled(400, 0);
        helper.assertTrue(MachineBatches.limitExceeded(beyond), "The old batch was past its limit before the save");
        CompoundTag stuckTag = ((CompoundTag) MachineBatch.CODEC.encodeStart(NbtOps.INSTANCE, beyond).getOrThrow()).copy();
        stuckTag.putInt("state", 1);
        MachineBatch loaded = MachineBatch.CODEC.parse(NbtOps.INSTANCE, stuckTag).getOrThrow();
        helper.assertTrue(loaded.loadedTicks() == 0 && loaded.progressAt() == 0,
                "A stuck batch loads waiting with its timer starting anew, it is " + loaded);
        helper.assertTrue(loaded.recipe().timeLimit().equals(Optional.of(5)), "The loaded stuck batch keeps its recipe's limit");
        helper.assertTrue(!MachineBatches.limitExceeded(loaded.withLoadedTicks(80)), "The new timer does not expire before the five-second limit");
        helper.assertTrue(MachineBatches.limitExceeded(loaded.withLoadedTicks(100)), "The new timer expires after the five-second limit");

        CompoundTag runningTag = ((CompoundTag) MachineBatch.CODEC.encodeStart(NbtOps.INSTANCE, old.polled(60, 0)).getOrThrow()).copy();
        runningTag.putInt("state", 0);
        MachineBatch running = MachineBatch.CODEC.parse(NbtOps.INSTANCE, runningTag).getOrThrow();
        helper.assertTrue(running.loadedTicks() == 60 && running.progressAt() == 0,
                "An old running batch keeps its loaded time, it is " + running);

        MachineBatch unlimited = MachineBatch.started(UUID.randomUUID(), machine, new CraftPurpose.Stock(BlockPos.ZERO),
                glassRecipe(Optional.empty()), 1, 0).withLoadedTicks(1_000_000L);
        helper.assertTrue(unlimited.recipe().timeLimit().isEmpty() && !MachineBatches.limitExceeded(unlimited),
                "A recipe with no time limit waits forever, it is " + unlimited);
        helper.succeed();
    }
}
