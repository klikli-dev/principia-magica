// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineFuel;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of a machine's fuel target: the golems keep a furnace's fuel at its target, from the storage's surplus only, and never put coal into the
 * input. A batch that waits for fuel is served first, and a machine with no fuel in storage does not block other work. Two golems do not overfill
 * a machine. Logs can be the fuel and the ingredient of the same recipe, and the fuel's count stays exact. A target changed mid-way is respected, and
 * the fuel a golem still carries goes back to storage.
 * <p>
 * The furnace is vanilla: it burns its fuel while it smelts, so a scene with a batch counts the burned fuel as burned, and the scenes without a batch
 * count the fuel as it stands.
 */
public class WorkshopFuelGameTests {

    static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    static final BlockPos SECOND_GOLEM_POS = new BlockPos(2, 2, 0);

    private static final Identifier COAL_ID = BuiltInRegistries.ITEM.getKey(Items.COAL);
    private static final Identifier LOG_ID = BuiltInRegistries.ITEM.getKey(Items.OAK_LOG);
    private static final Identifier LAVA_ID = BuiltInRegistries.ITEM.getKey(Items.LAVA_BUCKET);

    /**
     * The fuel target of the machine: an amount of the item.
     */
    static Machine.Fuel fuel(Identifier item, int amount) {
        return new Machine.Fuel(item, amount);
    }

    /**
     * Sets the fuel target of the machine at the position, keeping everything else of the workshop.
     */
    static void setFuel(ServerLevel level, UUID workshop, BlockPos machine, Optional<Machine.Fuel> target) {
        Workshop found = Workshops.of(level).get(workshop).orElseThrow();
        List<WorkshopPart> parts = new ArrayList<>();
        for (WorkshopPart part : found.parts()) {
            if (part.pos().equals(machine) && part.machine().isPresent()) {
                parts.add(new WorkshopPart(part.pos(), part.kind(), Optional.of(part.machine().get().withFuel(target))));
            } else {
                parts.add(part);
            }
        }
        Workshops.of(level).put(found.withParts(parts));
    }

    /**
     * The board, the furnaces placed, the golems connected to it, and the machines marked in the given order. The first golem marks them.
     */
    static Workshop board(GameTestHelper helper, ServerPlayer player, List<GolemEntity> golems, BlockPos... marked) {
        ServerLevel level = helper.getLevel();
        WorkshopLinkGameTests.placeBoard(helper, WorkshopMachineRunGameTests.BOARD_POS);
        WorkshopMachineGameTests.placeFurnace(helper, WorkshopMachineRunGameTests.FURNACE_POS);
        WorkshopMachineGameTests.placeFurnace(helper, WorkshopMachineRunGameTests.SECOND_FURNACE_POS);
        BlockPos board = helper.absolutePos(WorkshopMachineRunGameTests.BOARD_POS);
        for (GolemEntity golem : golems) {
            helper.assertTrue(WorkshopBoards.connect(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED,
                    "The golem connects to the board");
        }
        for (BlockPos pos : marked) {
            helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(pos), golems.get(0)) == WorkshopBoards.PartResult.LINKED,
                    "The machine at " + pos + " is marked");
        }
        return WorkshopBoards.at(level, board).orElseThrow();
    }

    static AbstractFurnaceBlockEntity second(GameTestHelper helper) {
        return (AbstractFurnaceBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(WorkshopMachineRunGameTests.SECOND_FURNACE_POS));
    }

    /**
     * The coal in the furnace's fuel slot, zero if the slot holds another item.
     */
    static int fuelCoal(AbstractFurnaceBlockEntity furnace) {
        return furnace.getItem(1).is(Items.COAL) ? furnace.getItem(1).getCount() : 0;
    }

    /**
     * A golem with the machine tablet of the recipe, so it can craft or fuel for the workshop once it is connected.
     */
    static GolemEntity golemWith(GameTestHelper helper, BlockPos rel, List<ContainerLink> links, MachineRecipe recipe) {
        return CraftingGameTests.craftingGolem(helper, rel, links, WorkshopMachineFlowGameTests.tablet(helper, recipe));
    }

    /**
     * The machine of the furnace's fuel: the furnace is kept at its fuel target while it idles. The chest holds ten coal, and no glass run is open.
     * The fuel never goes over the target, the coal is conserved at every tick, and the target is met.
     */
    public static void fuelIsKeptAtTheTargetWhileTheMachineIdles(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.COAL, 10));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = golemWith(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        setFuel(level, workshop.id(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS), Optional.of(fuel(COAL_ID, 4)));

        boolean[] ended = {false};
        helper.onEachTick(() -> {
            if (ended[0]) {
                return;
            }
            int fuel = fuelCoal(WorkshopMachineRunGameTests.furnace(helper));
            helper.assertTrue(fuel <= 4, "The fuel stays at the target, never over it: " + fuel + " coal");
            helper.assertTrue(WorkshopMachineFlowGameTests.countItem(helper, player, Items.COAL) == 10, "The coal is conserved at every tick");
        });
        helper.runAfterDelay(600, () -> {
            helper.assertTrue(fuelCoal(WorkshopMachineRunGameTests.furnace(helper)) == 4, "The furnace holds its target of four coal, it holds "
                    + fuelCoal(WorkshopMachineRunGameTests.furnace(helper)));
            ended[0] = true;
            helper.succeed();
        });
    }

    /**
     * A glass run in the furnace with the fuel target: the coal never lands in the input slot, and the glass is delivered.
     */
    public static void coalNeverGoesIntoTheInputSlot(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 2),
                new ItemStack(Items.SAND, 2), new ItemStack(Items.COAL, 10));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = golemWith(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        setFuel(level, workshop.id(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS), Optional.of(fuel(COAL_ID, 4)));

        helper.onEachTick(() -> helper.assertTrue(!WorkshopMachineRunGameTests.furnace(helper).getItem(0).is(Items.COAL),
                "Coal never goes into the input slot: " + WorkshopMachineRunGameTests.furnace(helper).getItem(0)));
        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) == 2,
                "Two glass are delivered, the chest holds " + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS)));
    }

    /**
     * A furnace with a fuel target and no coal in storage does not block the glass run of the other furnace, which holds its own coal. The other
     * furnace is marked first, so the golem picks it for the glass.
     */
    public static void noFuelInStorageDoesNotBlockOtherWork(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 2));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = golemWith(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = board(helper, player, List.of(golem), WorkshopMachineRunGameTests.SECOND_FURNACE_POS,
                WorkshopMachineRunGameTests.FURNACE_POS);
        second(helper).setItem(1, new ItemStack(Items.COAL, 8));
        setFuel(level, workshop.id(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS), Optional.of(fuel(COAL_ID, 4)));

        // The golem is idle for a while, with the fuel target open and no coal in storage, and only then the sand comes for the glass run
        int[] tick = {0};
        boolean[] sandPlaced = {false};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == 200 && !sandPlaced[0]) {
                sandPlaced[0] = true;
                ((Container) level.getBlockEntity(helper.absolutePos(WorkshopMachineRunGameTests.CHEST_POS))).setItem(0, new ItemStack(Items.SAND, 2));
            }
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(sandPlaced[0], "The sand is placed once the golem has been idle");
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) == 2,
                    "The glass run is delivered although the other furnace has no fuel in storage, the chest holds "
                            + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS));
        });
    }

    /**
     * Renamed coal is fuel too: the furnace takes that very renamed stack out of the pouch, and no coal is made. The coal stays at ten at every tick,
     * and the furnace holds its target of four.
     */
    public static void renamedCoalIsFuelAndIsNotCopied(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        ItemStack renamed = new ItemStack(Items.COAL, 10);
        renamed.set(DataComponents.CUSTOM_NAME, Component.literal("Ember"));
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0), renamed);
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = golemWith(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        setFuel(level, workshop.id(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS), Optional.of(fuel(COAL_ID, 4)));

        boolean[] ended = {false};
        helper.onEachTick(() -> {
            if (ended[0]) {
                return;
            }
            helper.assertTrue(WorkshopMachineFlowGameTests.countItem(helper, player, Items.COAL) == 10,
                    "The coal is conserved at every tick, it is " + WorkshopMachineFlowGameTests.countItem(helper, player, Items.COAL));
        });
        helper.runAfterDelay(600, () -> {
            helper.assertTrue(fuelCoal(WorkshopMachineRunGameTests.furnace(helper)) == 4, "The furnace holds its target of four coal, it holds "
                    + fuelCoal(WorkshopMachineRunGameTests.furnace(helper)));
            ended[0] = true;
            helper.succeed();
        });
    }

    /**
     * The fuel slot holds birch logs, so the furnace takes no coal: no golem claims the machine, and the coal in storage stays where it is. A claim
     * that could never insert would keep the golem for ever.
     */
    public static void fuelSlotHoldingOtherFuelIsNotClaimed(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.COAL, 10));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = golemWith(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        setFuel(level, workshop.id(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS), Optional.of(fuel(COAL_ID, 4)));
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.BIRCH_LOG, 2));

        helper.onEachTick(() -> helper.assertTrue(MachineFuel.claimOf(golem.getUUID()).isEmpty(), "No golem claims a furnace whose fuel slot holds other fuel"));
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.COAL) == 10,
                    "The coal stays in storage, the chest holds " + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.COAL));
            helper.succeed();
        });
    }

    /**
     * The furnace's fuel slot holds one lava bucket, which stacks to one, and the target is sixteen lava buckets: no more fits, so the target counts as
     * reached. The lava in storage stays there, and no golem claims the furnace.
     */
    public static void fuelThatNoMoreFitsIsNotClaimed(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        // Lava buckets stack to one: three buckets are three stacks
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.LAVA_BUCKET, 1), new ItemStack(Items.LAVA_BUCKET, 1), new ItemStack(Items.LAVA_BUCKET, 1));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = golemWith(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        setFuel(level, workshop.id(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS), Optional.of(fuel(LAVA_ID, 16)));
        WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.LAVA_BUCKET, 1));

        helper.onEachTick(() -> helper.assertTrue(MachineFuel.claimOf(golem.getUUID()).isEmpty(), "No golem claims a furnace that takes no more lava"));
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.LAVA_BUCKET) == 3,
                    "The lava stays in storage, the chest holds " + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.LAVA_BUCKET));
            helper.succeed();
        });
    }

    /**
     * A furnace refused its fuel while its contents were empty: no golem claims it while its contents stay so. Once the fuel slot holds a coal, the
     * contents differ and the golem brings the fuel, and the furnace holds its target.
     */
    public static void refusedFuelIsNotClaimedAgainUntilTheMachineChanges(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.COAL, 10));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = golemWith(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        BlockPos furnacePos = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        Machine.Fuel target = fuel(COAL_ID, 4);
        setFuel(level, workshop.id(), furnacePos, Optional.of(target));
        Machine machine = Workshops.of(level).get(workshop.id()).flatMap(found -> found.partAt(furnacePos)).flatMap(WorkshopPart::machine).orElseThrow();
        MachineFuel.refuse(level, furnacePos, machine, target);
        int[] tick = {0};
        helper.onEachTick(() -> {
            tick[0]++;
            if (tick[0] == 200) {
                WorkshopMachineRunGameTests.furnace(helper).setItem(1, new ItemStack(Items.COAL, 1));
            }
            if (tick[0] < 200) {
                helper.assertTrue(MachineFuel.claimOf(golem.getUUID()).isEmpty(), "The refused furnace is not claimed while its contents stay as they are");
                helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.COAL) == 10,
                        "No coal leaves storage for the refused furnace");
            }
        });
        helper.runAfterDelay(600, () -> {
            helper.assertTrue(fuelCoal(WorkshopMachineRunGameTests.furnace(helper)) == 4,
                    "Once the contents change, the furnace holds its target of four, it holds " + fuelCoal(WorkshopMachineRunGameTests.furnace(helper)));
            helper.succeed();
        });
    }

    /**
     * The golem holds a charcoal run in its craft stage with a log in its pouch, and the furnace's batch waits for fuel, the furnace taking logs as its
     * fuel. A golem that holds a run brings no fuel: the log in its pouch is the run's ingredient, and a claim would burn it. The run ends first, its log
     * goes back to storage, and the batch's charcoal is delivered once the furnace has its fuel.
     */
    public static void logsOfARunAreNotBurnedAsFuel(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        // One log in storage is the surplus the furnace could take as fuel; the log in the pouch is the run's own ingredient
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.CHARCOAL, Items.OAK_LOG}, 4),
                new ItemStack(Items.OAK_LOG, 1));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        MachineRecipe charcoal = new MachineRecipe(Identifier.fromNamespaceAndPath("minecraft", "furnace"),
                List.of(new MachineRecipe.Input(new ItemStack(Items.OAK_LOG), 1)), new ItemStack(Items.CHARCOAL), Optional.empty(), Optional.empty());
        GolemEntity golem = golemWith(helper, GOLEM_POS, links, charcoal);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        BlockPos furnace = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        setFuel(level, workshop.id(), furnace, Optional.of(fuel(LOG_ID, 2)));
        CraftPurpose stock = new CraftPurpose.Stock(helper.absolutePos(WorkshopMachineRunGameTests.CHEST_POS));
        Workshops.of(level).putBatch(MachineBatch.started(workshop.id(), GlobalPos.of(level.dimension(), furnace), stock,
                MachineBatches.batchRecipe(level, charcoal), 1));
        // The batch's log is in the input, so the batch smelts once the furnace has its fuel; the run's log is in the pouch, and its one craft waits
        WorkshopMachineRunGameTests.furnace(helper).setItem(0, new ItemStack(Items.OAK_LOG, 1));
        golem.getPouch().insert(new ItemStack(Items.OAK_LOG, 1));
        golem.setCraftRun(new CraftRun(CraftStage.CRAFT, stock, charcoal, 1));

        boolean[] heldRun = {false};
        boolean[] fuelSeen = {false};
        helper.onEachTick(() -> {
            if (golem.getCraftRun() != null) {
                heldRun[0] = true;
                helper.assertTrue(MachineFuel.claimOf(golem.getUUID()).isEmpty(), "A golem that holds a run brings no fuel, its logs are the run's");
            }
            if (WorkshopMachineRunGameTests.furnace(helper).getItem(1).is(Items.OAK_LOG)) {
                fuelSeen[0] = true;
            }
        });
        // A run that waits for its furnace ends after its wait; the run gives way at once, so the fuel comes well before that wait is over
        helper.runAfterDelay(150, () -> helper.assertTrue(fuelSeen[0],
                "The furnace gets its fuel before the run's wait is over"));
        helper.succeedWhen(() -> {
            helper.assertTrue(heldRun[0], "The golem held a run with logs, so the scene tests what it says");
            helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.CHARCOAL) >= 1,
                    "The waiting batch's charcoal is delivered, the chest holds " + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.CHARCOAL));
        });
    }

    /**
     * The only furnace has a batch that waits for fuel, and no run is open, since the furnace is busy. The golem brings the fuel, and the batch's glass
     * is delivered.
     */
    public static void runWaitingForAFurnaceThatWaitsForFuelIsResolved(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 4),
                new ItemStack(Items.SAND, 2), new ItemStack(Items.COAL, 10));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = golemWith(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        BlockPos furnace = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        setFuel(level, workshop.id(), furnace, Optional.of(fuel(COAL_ID, 4)));
        WorkshopMachineRunGameTests.furnace(helper).setItem(0, new ItemStack(Items.SAND, 1));
        CraftPurpose stock = new CraftPurpose.Stock(helper.absolutePos(WorkshopMachineRunGameTests.CHEST_POS));
        Workshops.of(level).putBatch(MachineBatch.started(workshop.id(), GlobalPos.of(level.dimension(), furnace), stock,
                MachineBatches.batchRecipe(level, WorkshopMachineFlowGameTests.vanillaGlass()), 1));

        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS) >= 1,
                "The glass of the waiting batch is delivered, the chest holds " + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.GLASS)));
    }

    /**
     * A batch waits for fuel in one furnace, while the other furnace has finished glass for the golem to collect. The fuel reaches the waiting
     * furnace before the golem collects the glass.
     */
    public static void batchWaitingForFuelIsServedFirst(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 4),
                new ItemStack(Items.COAL, 10));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = golemWith(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS,
                WorkshopMachineRunGameTests.SECOND_FURNACE_POS);
        UUID id = workshop.id();
        BlockPos waiting = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        BlockPos finished = helper.absolutePos(WorkshopMachineRunGameTests.SECOND_FURNACE_POS);
        setFuel(level, id, waiting, Optional.of(fuel(COAL_ID, 4)));

        // The waiting furnace has its sand and a batch of one glass, and no fuel; the other holds its finished glass and a batch that owes it
        WorkshopMachineRunGameTests.furnace(helper).setItem(0, new ItemStack(Items.SAND, 1));
        second(helper).setItem(1, new ItemStack(Items.COAL, 8));
        second(helper).setItem(2, new ItemStack(Items.GLASS, 1));
        CraftPurpose stock = new CraftPurpose.Stock(helper.absolutePos(WorkshopMachineRunGameTests.CHEST_POS));
        MachineRecipe glass = WorkshopMachineFlowGameTests.vanillaGlass();
        Workshops.of(level).putBatch(MachineBatch.started(id, GlobalPos.of(level.dimension(), waiting), stock,
                MachineBatches.batchRecipe(level, glass), 1));
        Workshops.of(level).putBatch(MachineBatch.started(id, GlobalPos.of(level.dimension(), finished), stock,
                MachineBatches.batchRecipe(level, glass), 1));

        boolean[] fuelSeen = {false};
        boolean[] ended = {false};
        helper.onEachTick(() -> {
            if (ended[0]) {
                return;
            }
            if (fuelCoal(WorkshopMachineRunGameTests.furnace(helper)) > 0) {
                fuelSeen[0] = true;
            }
            boolean collected = second(helper).getItem(2).isEmpty();
            helper.assertTrue(!collected || fuelSeen[0], "The finished glass is collected before the batch that waits for fuel gets any");
        });
        helper.runAfterDelay(800, () -> {
            helper.assertTrue(fuelSeen[0], "The waiting furnace gets fuel");
            ended[0] = true;
            helper.succeed();
        });
    }

    /**
     * Two furnaces, each with a fuel target of sixteen, and only sixteen coal in the storage, with sixteen sand for sixteen glass. The coal is spread
     * over both furnaces before either is filled to its target, so both get fuel, and the order finishes without help.
     */
    public static void scarceFuelIsSharedBetweenTwoFurnaces(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS, Items.COAL, Items.SAND}, 0),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.SAND, 16));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = golemWith(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS,
                WorkshopMachineRunGameTests.SECOND_FURNACE_POS);
        UUID id = workshop.id();
        setFuel(level, id, helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS), Optional.of(fuel(COAL_ID, 16)));
        setFuel(level, id, helper.absolutePos(WorkshopMachineRunGameTests.SECOND_FURNACE_POS), Optional.of(fuel(COAL_ID, 16)));
        UUID order = WorkshopOrders.place(level, id, new ItemStack(Items.GLASS), 16, Optional.empty(), Optional.of(player.getUUID()))
                .order().orElseThrow().id();

        boolean[] fuelled = {false, false};
        helper.onEachTick(() -> {
            fuelled[0] |= fuelCoal(WorkshopMachineRunGameTests.furnace(helper)) > 0;
            fuelled[1] |= fuelCoal(second(helper)) > 0;
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(fuelled[0] && fuelled[1], "Both furnaces get fuel from the shared coal, the first got " + fuelled[0] + ", the second "
                    + fuelled[1]);
            helper.assertTrue(Workshops.of(level).get(id).orElseThrow().order(order).isEmpty(), "The order finishes without help");
        });
    }

    /**
     * Two golems and one furnace with a fuel target of four: the furnace never holds more than four, and the coal is conserved at every tick.
     */
    public static void twoGolemsDoNotOverfillAMachine(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.COAL, 10));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity first = golemWith(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        GolemEntity second = golemWith(helper, SECOND_GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, first, second);
        Workshop workshop = board(helper, player, List.of(first, second), WorkshopMachineRunGameTests.FURNACE_POS);
        setFuel(level, workshop.id(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS), Optional.of(fuel(COAL_ID, 4)));

        boolean[] ended = {false};
        helper.onEachTick(() -> {
            if (ended[0]) {
                return;
            }
            int fuel = fuelCoal(WorkshopMachineRunGameTests.furnace(helper));
            helper.assertTrue(fuel <= 4, "Two golems do not overfill the furnace: it holds " + fuel + " coal");
            // Only one golem brings fuel to the machine at a time, so the coal the golems carry for it never goes beyond what it still needs
            int carried = first.getPouch().count(stack -> stack.is(Items.COAL)) + second.getPouch().count(stack -> stack.is(Items.COAL));
            helper.assertTrue(carried + fuel <= 4, "The golems carry no more coal than the furnace still needs: " + carried + " carried, " + fuel + " held");
            helper.assertTrue(WorkshopMachineFlowGameTests.countItem(helper, player, Items.COAL) == 10, "The coal is conserved at every tick");
        });
        helper.runAfterDelay(800, () -> {
            helper.assertTrue(fuelCoal(WorkshopMachineRunGameTests.furnace(helper)) == 4, "The furnace holds its target of four coal, it holds "
                    + fuelCoal(WorkshopMachineRunGameTests.furnace(helper)));
            ended[0] = true;
            helper.succeed();
        });
    }

    /**
     * Logs are the fuel of the furnace and the ingredient of its charcoal, the stock of which is four. The logs and the charcoal, with the logs the
     * furnace burned, add up to the eight logs at every tick: the fuel is not taken for an ingredient, and an ingredient is not taken for the fuel.
     */
    public static void logsAreFuelAndIngredientOfTheSameRecipe(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.CHARCOAL}, 4),
                new ItemStack(Items.OAK_LOG, 8));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        MachineRecipe charcoal = new MachineRecipe(Identifier.fromNamespaceAndPath("minecraft", "furnace"),
                List.of(new MachineRecipe.Input(new ItemStack(Items.OAK_LOG), 1)), new ItemStack(Items.CHARCOAL), Optional.empty(), Optional.empty());
        GolemEntity golem = golemWith(helper, GOLEM_POS, links, charcoal);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        setFuel(level, workshop.id(), helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS), Optional.of(fuel(LOG_ID, 2)));

        // The logs that went into the fuel slot, counted where they leave the pouch: a log that went into the fuel and burned in the same tick never
        // shows in the fuel slot, so the burned logs are the logs that went in, less the ones still in the slot
        int[] fuelIn = {0};
        int[] pouchBefore = {0};
        int[] inputBefore = {0};
        helper.onEachTick(() -> {
            AbstractFurnaceBlockEntity furnace = WorkshopMachineRunGameTests.furnace(helper);
            int fuelNow = furnace.getItem(1).is(Items.OAK_LOG) ? furnace.getItem(1).getCount() : 0;
            int inputNow = furnace.getItem(0).is(Items.OAK_LOG) ? furnace.getItem(0).getCount() : 0;
            int pouchNow = golem.getPouch().count(stack -> stack.is(Items.OAK_LOG));
            if (pouchNow < pouchBefore[0]) {
                // What left the pouch and did not arrive in the input went into the fuel
                fuelIn[0] += Math.max(0, pouchBefore[0] - pouchNow - Math.max(0, inputNow - inputBefore[0]));
            }
            pouchBefore[0] = pouchNow;
            inputBefore[0] = inputNow;
            helper.assertTrue(fuelNow <= 2, "The fuel holds at most its target of two logs: " + fuelNow);
            int logs = WorkshopMachineFlowGameTests.countItem(helper, player, Items.OAK_LOG);
            int charcoalCount = WorkshopMachineFlowGameTests.countItem(helper, player, Items.CHARCOAL);
            int burned = fuelIn[0] - fuelNow;
            helper.assertTrue(logs + charcoalCount + burned == 8, "Logs and charcoal add up to eight with the burned logs: " + logs + " logs, "
                    + charcoalCount + " charcoal, " + burned + " burned");
        });
        helper.succeedWhen(() -> helper.assertTrue(CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.CHARCOAL) == 4,
                "Four charcoal are delivered, the chest holds " + CraftingGameTests.countIn(helper, WorkshopMachineRunGameTests.CHEST_POS, Items.CHARCOAL)));
    }

    /**
     * The target is removed mid-way: the furnace keeps the fuel it holds, no more fuel comes, and the coal the golem still carries goes back to the
     * storage.
     */
    public static void targetRemovedMidWayStopsTheFuel(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.COAL, 10));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.BOTH));
        GolemEntity golem = golemWith(helper, GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = board(helper, player, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        BlockPos furnace = helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS);
        setFuel(level, workshop.id(), furnace, Optional.of(fuel(COAL_ID, 4)));

        // The target is removed at the tick the furnace should hold its four coal, and the fuel after that is checked against what it held then
        int[] tick = {0};
        int[] changed = {-1};
        boolean[] ended = {false};
        helper.onEachTick(() -> {
            if (ended[0]) {
                return;
            }
            tick[0]++;
            int fuel = fuelCoal(WorkshopMachineRunGameTests.furnace(helper));
            if (tick[0] == 300) {
                helper.assertTrue(fuel >= 1, "The furnace holds fuel before the target is removed");
                changed[0] = fuel;
                setFuel(level, workshop.id(), furnace, Optional.empty());
            }
            if (changed[0] >= 0) {
                helper.assertTrue(fuel <= changed[0], "No fuel comes after the target is removed: " + fuel + " coal, was " + changed[0]);
            }
            helper.assertTrue(WorkshopMachineFlowGameTests.countItem(helper, player, Items.COAL) == 10, "The coal is conserved at every tick");
        });
        helper.runAfterDelay(900, () -> {
            helper.assertTrue(changed[0] >= 0, "The target is removed once the furnace holds its fuel");
            helper.assertTrue(golem.getPouch().count(stack -> stack.is(Items.COAL)) == 0, "The coal the golem carries returns to storage");
            ended[0] = true;
            helper.succeed();
        });
    }
}
