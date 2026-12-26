// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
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
                    List.of(CraftingGameTests.link(helper, ProductionStartGameTests.chestPos(), ContainerRole.SORTED)),
                    ProductionStartGameTests.chestTablet(helper));
            golem.setOwnerUUID(scene.player().getUUID());
            helper.assertTrue(WorkshopBoards.connect(scene.player(), level, scene.board(), golem) == WorkshopBoards.ConnectResult.CONNECTED,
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
}
