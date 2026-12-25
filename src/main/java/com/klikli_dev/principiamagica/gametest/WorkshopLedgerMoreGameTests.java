// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecord;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecords;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopOrders;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.gametest.WorkshopLedgerGameTests.Scene;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.IntConsumer;

/**
 * Gametests of the ledger's remaining cases: a creative player takes a record, a keep-in-stock target is kept while an order to the player is made, an
 * order is cancelled while its record collects, and a golem dies or is picked up while it carries results or ingredients of such an order. Every tick
 * of each window the items must balance, see {@link WorkshopLedgerGameTests}.
 */
public class WorkshopLedgerMoreGameTests {

    private static final BlockPos SORTED_POS = new BlockPos(4, 2, 0);
    private static final int COAL = 16;
    private static final int WINDOW = 600;
    /** The window of the furnace scene: four glass in one vanilla furnace take about 800 ticks. */
    private static final int FURNACE_WINDOW = 1000;

    /**
     * Runs the step on every tick of the window, with the tick number.
     */
    static void eachTick(GameTestHelper helper, int window, IntConsumer step) {
        for (int tick = 1; tick <= window; tick++) {
            int at = tick;
            helper.runAfterDelay(tick, () -> step.accept(at));
        }
    }

    /**
     * @return the collecting record of the player in the workshop, if one is open
     */
    static Optional<DeliveryRecord> collectingOf(ServerLevel level, UUID workshop, UUID player) {
        return Workshops.of(level).records().stream()
                .filter(record -> record.workshop().equals(workshop) && record.player().equals(player) && record.stage() == DeliveryRecord.Stage.COLLECTING)
                .findFirst();
    }

    private static int torchesIn(GolemEntity golem) {
        return golem.getPouch().count(stack -> stack.is(Items.TORCH));
    }

    private static int coalIn(GolemEntity golem) {
        return golem.getPouch().count(stack -> stack.is(Items.COAL));
    }

    /**
     * A creative player takes a waiting record whole: the record is handed over, and the four torches are in the inventory. The mock player is made
     * with the mode, since the mock's setGameMode does not change what the player reports as its mode.
     */
    public static void creativePlayerTakesRecord(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Scene scene = WorkshopLedgerGameTests.build(helper, COAL, 0);
        Player creative = helper.makeMockPlayer(GameType.CREATIVE);
        WorkshopPickupGameTests.waitingRecord(level, scene.workshop(), creative.getUUID(), new ItemStack(Items.TORCH, 4));
        UUID record = WorkshopPickupGameTests.onlyRecord(level, scene.workshop()).id();
        helper.assertTrue(DeliveryRecords.handOver(level, creative, record) == DeliveryRecords.Result.GIVEN_ALL, "A creative player takes the whole record");
        helper.assertTrue(creative.getInventory().countItem(Items.TORCH) == 4, "The four torches are in the creative inventory");
        helper.succeed();
    }
    /**
     * The chest keeps its torches at the keep-in-stock target while an order to the player is made: the target's torches are not taken, so the order
     * is crafted, and the chest keeps its target.
     */
    public static void keepInStockTargetIsUntouchedByOrderToPlayer(GameTestHelper helper) {
        Scene scene = WorkshopLedgerGameTests.build(helper, COAL, 7, 8);
        ServerLevel level = helper.getLevel();
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 4, scene.players().get(0).getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(CraftingGameTests.countIn(helper, SORTED_POS, Items.TORCH) == 8, "The chest keeps its eight torches, the target");
            helper.assertTrue(WorkshopLedgerGameTests.waitingFor(level, scene.workshop(), scene.players().get(0).getUUID()) == 4,
                    "The order is delivered to the player's record");
            helper.assertTrue(WorkshopLedgerGameTests.everywhere(helper, scene.golems(), scene.players(), scene.workshop(), Items.COAL) == COAL - 1,
                    "One craft of four is made, the stock target is not used");
            helper.succeed();
        });
    }

    /**
     * An order to the player is cancelled while its record collects: the items it holds go back to storage, and no collecting record is left.
     */
    public static void cancelWhileCollectingLeavesNoRecord(GameTestHelper helper) {
        Scene scene = WorkshopLedgerGameTests.build(helper, COAL, 0);
        ServerLevel level = helper.getLevel();
        UUID owner = scene.players().get(0).getUUID();
        UUID order = WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 16, owner).order().orElseThrow().id();
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);
        boolean[] cancelled = {false};
        eachTick(helper, WINDOW, tick -> {
            if (!cancelled[0] && collectingOf(level, scene.workshop(), owner).map(record -> record.count() > 0).orElse(false)) {
                WorkshopOrders.cancel(level, scene.workshop(), order);
                cancelled[0] = true;
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(cancelled[0], "The order is cancelled while its record collects");
            helper.assertTrue(collectingOf(level, scene.workshop(), owner).isEmpty(), "No collecting record is left");
            helper.assertTrue(Workshops.of(level).get(scene.workshop()).orElseThrow().orders().isEmpty(), "The order is gone");
            helper.succeed();
        });
    }

    /**
     * A golem dies while it carries results of an order to the player: the results lie on the ground and are counted, and the order is still finished
     * with a second golem.
     */
    public static void deathWithResultsKeepsItems(GameTestHelper helper) {
        Scene scene = WorkshopLedgerGameTests.build(helper, COAL, 0);
        WorkshopLedgerGameTests.addGolem(helper, scene);
        ServerLevel level = helper.getLevel();
        UUID owner = scene.players().get(0).getUUID();
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 8, owner);
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);
        // Which golem takes the order's runs is decided by the order of the claims, so the golem that dies is the one that carries results
        GolemEntity[] victim = {null};
        eachTick(helper, WINDOW, tick -> {
            for (GolemEntity golem : scene.golems()) {
                // Carrying results: the pouch holds them, or the golem's run is delivering them to the record
                boolean carries = torchesIn(golem) > 0 || golem.getCraftRun() != null && golem.getCraftRun().stage() == CraftStage.DELIVER;
                if (victim[0] == null && carries) {
                    victim[0] = golem;
                    golem.hurtServer(level, level.damageSources().generic(), 1000F);
                }
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            GolemEntity first = victim[0];
            helper.assertTrue(first != null, "The golem dies while it carries results");
            helper.assertTrue(!first.isAlive(), "The golem stays dead");
            helper.assertTrue(WorkshopLedgerGameTests.waitingFor(level, scene.workshop(), owner) == 8, "The order is still delivered in full");
            helper.succeed();
        });
    }

    /**
     * A golem dies while it carries ingredients of an order to the player: the coal and sticks lie on the ground, and the balance holds.
     */
    public static void deathWithIngredientsKeepsItems(GameTestHelper helper) {
        Scene scene = WorkshopLedgerGameTests.build(helper, COAL, 0);
        ServerLevel level = helper.getLevel();
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 8, scene.players().get(0).getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);
        GolemEntity golem = scene.golems().get(0);
        boolean[] died = {false};
        eachTick(helper, WINDOW, tick -> {
            if (!died[0] && coalIn(golem) > 0) {
                golem.hurtServer(level, level.damageSources().generic(), 1000F);
                died[0] = true;
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(died[0], "The golem dies while it carries ingredients");
            helper.assertTrue(!golem.isAlive(), "The golem stays dead");
            helper.succeed();
        });
    }

    /**
     * A golem is picked up with a stylus while it carries results of an order to the player: the golem goes into the owner's inventory as an item, and
     * the results are not lost; the balance holds on every tick.
     */
    public static void pickUpWithResultsKeepsItems(GameTestHelper helper) {
        Scene scene = WorkshopLedgerGameTests.build(helper, COAL, 0);
        ServerLevel level = helper.getLevel();
        ServerPlayer owner = scene.players().get(0);
        WorkshopOrders.placeToPlayer(level, scene.workshop(), new ItemStack(Items.TORCH), 8, owner.getUUID());
        WorkshopLedgerGameTests.checkEveryTick(helper, scene);
        GolemEntity golem = scene.golems().get(0);
        boolean[] picked = {false};
        eachTick(helper, WINDOW, tick -> {
            if (!picked[0] && torchesIn(golem) > 0) {
                picked[0] = StylusItem.pickUp(owner, golem);
            }
        });
        helper.runAfterDelay(WorkshopLedgerGameTests.FINISH, () -> {
            helper.assertTrue(picked[0], "The golem is picked up while it carries results");
            helper.assertTrue(!golem.isAlive(), "The picked up golem is gone from the world");
            helper.succeed();
        });
    }

    /**
     * A real furnace makes glass for an order to the player. Sand and glass are conserved one for one on every tick, wherever they are: in the chest,
     * the furnace, the golem's pouch, the player's record and inventory. The furnace burns its coal as fuel, so the coal is not counted here, and the
     * order is delivered to the player's record.
     */
    public static void furnaceGlassToPlayerConserves(GameTestHelper helper) {
        WorkshopMachineRunGameTests.clearMachines(helper);
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        CraftingGameTests.sortedChest(helper, WorkshopMachineRunGameTests.CHEST_POS, CraftingGameTests.stock(new Item[]{Items.GLASS}, 0),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.SAND, 8));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, WorkshopMachineRunGameTests.CHEST_POS, ContainerRole.SORTED));
        GolemEntity golem = WorkshopFuelGameTests.golemWith(helper, WorkshopFuelGameTests.GOLEM_POS, links, WorkshopMachineFlowGameTests.vanillaGlass());
        ServerPlayer owner = WorkshopLinkGameTests.owner(helper, golem);
        Workshop workshop = WorkshopFuelGameTests.board(helper, owner, List.of(golem), WorkshopMachineRunGameTests.FURNACE_POS);
        UUID id = workshop.id();
        WorkshopFuelGameTests.setFuel(level, id, helper.absolutePos(WorkshopMachineRunGameTests.FURNACE_POS),
                Optional.of(WorkshopFuelGameTests.fuel(BuiltInRegistries.ITEM.getKey(Items.COAL), 4)));
        List<GolemEntity> golems = List.of(golem);
        List<ServerPlayer> players = List.of(owner);
        int sand = WorkshopLedgerGameTests.everywhere(helper, golems, players, id, Items.SAND);
        int glass = WorkshopLedgerGameTests.everywhere(helper, golems, players, id, Items.GLASS);
        WorkshopOrders.placeToPlayer(level, id, new ItemStack(Items.GLASS), 4, owner.getUUID());
        // A vanilla furnace smelts one glass in 200 ticks, so four glass take about 800 ticks in one furnace
        int window = FURNACE_WINDOW;
        for (int tick = 1; tick <= window; tick++) {
            helper.runAfterDelay(tick, () -> {
                int now = WorkshopLedgerGameTests.everywhere(helper, golems, players, id, Items.SAND)
                        + WorkshopLedgerGameTests.everywhere(helper, golems, players, id, Items.GLASS);
                helper.assertTrue(now == sand + glass, "Sand and glass must be conserved: " + now + " against " + (sand + glass));
            });
        }
        helper.runAfterDelay(window + 1, () -> {
            helper.assertTrue(WorkshopLedgerGameTests.waitingFor(level, id, owner.getUUID()) == 4, "The four glass are delivered to the player's record");
            helper.succeed();
        });
    }
}
