// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Result;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Scenes of the production with several golems, checked every tick by {@link #consistent}: what the record says of the raw items, what the silos hold
 * and what the golems carry and claim always agree.
 */
public final class ProductionScenesGameTests {

    private static final BlockPos SECOND_GOLEM_POS = new BlockPos(0, 2, 2);
    private static final BlockPos THIRD_GOLEM_POS = new BlockPos(0, 2, 4);
    /** The tick the scene finishes on: after every check, which run before it, see {@link ProductionLedger#everyTick}. */
    private static final int FINISH = 1201;
    private static final BlockPos CHEST_POS = new BlockPos(2, 2, 0);
    private static final BlockPos SILO_TWO_POS = new BlockPos(4, 2, 4);

    private ProductionScenesGameTests() {
    }

    /**
     * B1 and the invariants of every tick: the production's raw items are the silos' items, the golems' carries and the outstanding items, a golem's
     * claims never exceed the outstanding items, and a golem's load is the record's entry of it. Checked each tick while the production runs.
     */
    static void consistent(GameTestHelper helper, ServerLevel level, UUID order, List<GolemEntity> golems) {
        Production production = Productions.of(level, order).orElse(null);
        if (production == null) {
            return;
        }

        for (Amount raw : production.plan().raw()) {
            ItemStack kind = raw.item();
            int collected = production.collectedOf(kind);
            int carried = production.carriedOf(kind);
            helper.assertTrue(collected + carried <= raw.count(), "Collected and carried are within the raw items: " + collected + " + " + carried
                    + " of " + raw.count());

            int inSilos = 0;
            for (BlockPos pos : production.silos()) {
                if (level.getBlockEntity(pos) instanceof SiloBlockEntity silo) {
                    inSilos += silo.count(kind);
                }
            }
            if (production.stage() == Production.Stage.COLLECTING) {
                helper.assertTrue(inSilos == collected, "The silos hold what the record collected: " + inSilos + " against " + collected);
            }

            int outstanding = raw.count() - collected - carried;
            int claimed = 0;
            for (GolemEntity golem : golems) {
                var claim = Productions.claimOf(golem.getUUID());
                if (claim.isPresent() && claim.get().order().equals(order) && ItemStack.isSameItemSameComponents(claim.get().item(), kind)) {
                    claimed += claim.get().count();
                }
            }
            helper.assertTrue(claimed <= outstanding, "The claims never exceed the outstanding items: " + claimed + " of " + outstanding);
        }

        for (GolemEntity golem : golems) {
            var load = golem.getLoad();
            if (load != null && load.order().equals(order)) {
                boolean recorded = production.carried().stream().anyMatch(carry -> carry.golem().equals(golem.getUUID())
                        && carry.count() == load.count() && ItemStack.isSameItemSameComponents(carry.item(), load.item()));
                helper.assertTrue(recorded, "A golem's load is the record's entry of it: " + load);
                int inPouch = golem.getPouch().count(stack -> ItemStack.isSameItemSameComponents(stack, load.item()));
                helper.assertTrue(inPouch >= load.count(), "The pouch holds the load: " + inPouch + " of " + load.count());
            }
        }
    }

    /**
     * B1: three golems collect the six logs of three chests, each golem under its own claim, and the silo holds all six when the production is done.
     * Every tick, the invariants of {@link #consistent} hold.
     */
    public static void threeGolemsCollectTheLogsOnce(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 6));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);

        List<GolemEntity> golems = new ArrayList<>();
        golems.add(scene.golem());
        for (BlockPos pos : List.of(SECOND_GOLEM_POS, THIRD_GOLEM_POS)) {
            GolemEntity golem = CraftingGameTests.craftingGolem(helper, pos,
                    List.of(CraftingGameTests.link(helper, ProductionStartGameTests.chestPos(), ContainerRole.BOTH)),
                    ProductionStartGameTests.chestTablet(helper));
            golem.setOwnerUUID(scene.player().getUUID());
            helper.assertTrue(WorkshopLinkGameTests.connectForTest(scene.player(), level, scene.board(), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                    "A golem connects to the workshop");
            golems.add(golem);
        }

        Order order = scene.order(new ItemStack(Items.CHEST), 3);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        Map<Item, Integer> start = ProductionLedger.start(helper, golems, List.of(scene.player()), scene.id(), List.of(Items.OAK_LOG));
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "Three chests start");
        for (int tick = 1; tick < FINISH; tick++) {
            helper.runAfterDelay(tick, () -> {
                consistent(helper, level, order.id(), golems);
                ProductionLedger.check(helper, scene.id(), order.id(), golems, List.of(scene.player()), start);
            });
        }

        helper.runAfterDelay(FINISH, () -> {
            ItemStack log = new ItemStack(Items.OAK_LOG);
            int inSilo = ProductionStartGameTests.silo(helper).count(log);
            helper.assertTrue(inSilo == 6, "All six logs are in the silo, got " + inSilo);
            Production production = Productions.of(level, order.id()).orElseThrow();
            helper.assertTrue(production.stage() == Production.Stage.CRAFTING, "All collected: the production crafts, got " + production.stage());
            helper.assertTrue(production.carried().isEmpty(), "Nothing is carried, got " + production.carried());
            ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }

    /**
     * A player takes the reserved logs out of the chest, and puts them back later. While they are out, the record names them as missing, the golem
     * collects nothing, and the ledger counts them in the player's inventory. Once they are back, the golem collects them.
     */
    public static void playerTakesReservedLogsAndPutsThemBack(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        List<GolemEntity> golems = List.of(scene.golem());
        List<ServerPlayer> players = List.of(scene.player());
        Map<Item, Integer> start = ProductionLedger.start(helper, golems, players, scene.id(), List.of(Items.OAK_LOG));
        helper.assertTrue(scene.tryStart(order).start() == Start.STARTED, "The chest starts");
        ProductionLedger.everyTick(helper, 899, scene.id(), order.id(), golems, players, start);

        helper.runAfterDelay(2, () -> {
            Container chest = chestOf(helper);
            int slot = 0;
            while (slot < chest.getContainerSize() && !chest.getItem(slot).is(Items.OAK_LOG)) {
                slot++;
            }
            ItemStack taken = chest.removeItem(slot, 2);
            helper.assertTrue(taken.getCount() == 2 && scene.player().getInventory().add(taken), "The player takes the two logs");
            Production production = Productions.of(level, order.id()).orElseThrow();
            helper.assertTrue(!Productions.missingOf(level, production).isEmpty(), "The record names the logs as missing while the player has them");
        });
        helper.runAfterDelay(200, () -> {
            Production production = Productions.of(level, order.id()).orElseThrow();
            helper.assertTrue(production.collected().isEmpty() && ProductionStartGameTests.silo(helper).used() == 0,
                    "Nothing is collected while the logs are out, got " + production.collected());
            Inventory inventory = scene.player().getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.is(Items.OAK_LOG)) {
                    inventory.removeItem(slot, stack.getCount());
                }
            }
            chestOf(helper).setItem(0, new ItemStack(Items.OAK_LOG, 2));
            // The chest's first slot is empty again after the take, so the put-back logs go there
        });
        helper.runAfterDelay(FINISH, () -> {
            Production production = Productions.of(level, order.id()).orElseThrow();
            helper.assertTrue(production.stage() == Production.Stage.CRAFTING, "The put-back logs are collected, got " + production.stage());
            helper.assertTrue(ProductionStartGameTests.silo(helper).count(new ItemStack(Items.OAK_LOG)) == 2, "Both logs are in the silo");
            ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }

    /**
     * Two orders for chests with two desks and two silos: each order owns a silo of its own, both productions collect, and the ledger holds for both.
     */
    public static void twoOrdersShareTheSilosOfTwoDesks(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 4));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkSilo(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ProductionStartGameTests.linkDesk(helper, scene, new BlockPos(8, 2, 4));
        ProductionStartGameTests.linkDesk(helper, scene, new BlockPos(8, 2, 6));
        WorkshopBuiltPartsGameTests.placeSilo(helper, SILO_TWO_POS);
        helper.assertTrue(WorkshopBoards.togglePart(scene.player(), level, scene.board(), helper.absolutePos(SILO_TWO_POS), scene.golem())
                == WorkshopBoards.PartResult.LINKED, "The second silo links");

        Order first = scene.order(new ItemStack(Items.CHEST), 1);
        Order second = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(first, second)));
        List<GolemEntity> golems = List.of(scene.golem());
        List<ServerPlayer> players = List.of(scene.player());
        Map<Item, Integer> start = ProductionLedger.start(helper, golems, players, scene.id(), List.of(Items.OAK_LOG));
        helper.assertTrue(scene.tryStart(first).start() == Start.STARTED, "The first chest starts");
        Result secondStart = scene.tryStart(second);
        helper.assertTrue(secondStart.start() == Start.STARTED, "The second chest starts with its own silo, got " + secondStart);
        ProductionLedger.everyTick(helper, FINISH - 1, scene.id(), first.id(), golems, players, start);
        ProductionLedger.everyTick(helper, FINISH - 1, scene.id(), second.id(), golems, players, start);

        helper.runAfterDelay(FINISH, () -> {
            Production one = Productions.of(level, first.id()).orElseThrow();
            Production two = Productions.of(level, second.id()).orElseThrow();
            helper.assertTrue(one.stage() == Production.Stage.CRAFTING && two.stage() == Production.Stage.CRAFTING,
                    "Both productions collect all their logs, got " + one.stage() + " and " + two.stage());
            helper.assertTrue(!one.silos().equals(two.silos()), "The two productions own different silos");
            int inSilos = silo(level, helper.absolutePos(SILO_TWO_POS)).count(new ItemStack(Items.OAK_LOG))
                    + ProductionStartGameTests.silo(helper).count(new ItemStack(Items.OAK_LOG));
            helper.assertTrue(inSilos == 4, "Four logs are in the two silos, got " + inSilos);
            ProductionCollectGameTests.cleanUp(level, scene.id(), first.id());
            ProductionCollectGameTests.cleanUp(level, scene.id(), second.id());
            helper.succeed();
        });
    }

    private static SiloBlockEntity silo(ServerLevel level, BlockPos pos) {
        return (SiloBlockEntity) level.getBlockEntity(pos);
    }

    private static Container chestOf(GameTestHelper helper) {
        return (Container) helper.getLevel().getBlockEntity(helper.absolutePos(CHEST_POS));
    }
}
