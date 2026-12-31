// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Result;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions.Start;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Step;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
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
 * Scenes of the production with several golems, checked every tick by {@link #consistent}: the fetched ledger stays within the plan and raw kinds
 * that no step produces never enter the order's vessels. The world ledger and record balance are checked by {@link ProductionLedger}.
 */
public final class ProductionScenesGameTests {

    private static final BlockPos SECOND_GOLEM_POS = new BlockPos(0, 2, 2);
    private static final BlockPos THIRD_GOLEM_POS = new BlockPos(0, 2, 4);
    /** The tick the scene finishes on: after every check, which run before it, see {@link ProductionLedger#everyTick}. */
    private static final int FINISH = 1201;
    private static final BlockPos CHEST_POS = new BlockPos(2, 2, 0);
    private static final BlockPos ARCHIVE_TWO_POS = new BlockPos(4, 2, 4);

    private ProductionScenesGameTests() {
    }

    /**
     * The invariants of every tick: fetched raws never exceed the plan, raw kinds that no step produces never appear in the order's vessels, and the
     * world and record ledgers hold.
     */
    static void consistent(GameTestHelper helper, ServerLevel level, UUID order, List<GolemEntity> golems) {
        Production production = Productions.of(level, order).orElse(null);
        if (production == null) {
            return;
        }

        for (Amount raw : production.plan().raw()) {
            ItemStack kind = raw.item();
            int fetched = production.fetchedOf(kind);
            helper.assertTrue(fetched <= raw.count(), "Fetched raws are within the raw items: " + fetched + " of " + raw.count());
            boolean produced = production.plan().steps().stream().anyMatch(step -> step.produces().stream()
                    .anyMatch(made -> ItemStack.isSameItemSameComponents(made.item(), kind)));
            if (!produced) {
                int inArchives = 0;
                for (BlockPos pos : production.slates()) {
                    if (level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity archive) {
                        inArchives += archive.count(kind);
                    }
                }
                helper.assertTrue(inArchives == 0, "A raw kind that no step produces never enters a vessel: " + inArchives + " of " + kind);
            }
        }
    }

    /**
     * Three golems make three chests from six logs: raws stay in storage and are fetched straight into the golems' pouches, no raw enters an archive, and
     * the ledger holds on every tick.
     */
    public static void threeGolemsCollectTheLogsOnce(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 6));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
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
        Productions.enableCraftingFor(scene.id());
        for (int tick = 1; tick < FINISH; tick++) {
            helper.runAfterDelay(tick, () -> {
                consistent(helper, level, order.id(), golems);
                ProductionLedger.check(helper, scene.id(), order.id(), golems, List.of(scene.player()), start);
            });
        }

        helper.runAfterDelay(FINISH, () -> {
            int inArchive = ProductionStartGameTests.archiveSlate(helper).count(new ItemStack(Items.OAK_LOG));
            helper.assertTrue(inArchive == 0, "No raw log enters the archive, got " + inArchive);
            ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }

    /**
     * A player takes the reserved logs out of the chest, and puts them back later. While they are out, the production reports them as missing and
     * waits; once they are back, the production goes on. The ledger counts them in the player's inventory while they are out.
     */
    public static void playerTakesReservedLogsAndPutsThemBack(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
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
            helper.assertTrue(ProductionStartGameTests.archiveSlate(helper).count(new ItemStack(Items.OAK_LOG)) == 0,
                    "No raw log enters the archive while the logs are out");
            OrderAccounting.State state = OrderAccounting.stateOf(level, scene.workshop(), order);
            helper.assertTrue(state == OrderAccounting.State.WAITING_INGREDIENTS, "The order waits and reports missing ingredients, got " + state);
            Inventory inventory = scene.player().getInventory();
            for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
                ItemStack stack = inventory.getItem(slot);
                if (stack.is(Items.OAK_LOG)) {
                    inventory.removeItem(slot, stack.getCount());
                }
            }
            chestOf(helper).setItem(0, new ItemStack(Items.OAK_LOG, 2));
        });
        helper.runAfterDelay(FINISH, () -> {
            Production production = Productions.of(level, order.id()).orElseThrow();
            helper.assertTrue(production.stage() == Production.Stage.CRAFTING, "The put-back logs let the production go on, got " + production.stage());
            helper.assertTrue(Productions.missingOf(level, production).isEmpty(), "The storage holds the logs again");
            ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }

    /**
     * Two orders for chests with two desks and two archives: each order owns an archive of its own, both productions are crafting and reserve their logs in
     * storage, and the ledger holds for both.
     */
    public static void twoOrdersShareTheArchivesOfTwoDesks(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 4));
        ServerLevel level = scene.level();
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        ProductionStartGameTests.linkDesk(helper, scene, new BlockPos(8, 2, 4));
        ProductionStartGameTests.placeClock(helper, new BlockPos(9, 2, 4));
        WorkshopBuiltPartsGameTests.placeArchiveWall(helper, ARCHIVE_TWO_POS);
        helper.assertTrue(WorkshopBoards.togglePart(scene.player(), level, scene.board(), helper.absolutePos(ARCHIVE_TWO_POS), scene.golem())
                == WorkshopBoards.PartResult.LINKED, "The second archive links");

        Order first = scene.order(new ItemStack(Items.CHEST), 1);
        Order second = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(first, second)));
        List<GolemEntity> golems = List.of(scene.golem());
        List<ServerPlayer> players = List.of(scene.player());
        Map<Item, Integer> start = ProductionLedger.start(helper, golems, players, scene.id(), List.of(Items.OAK_LOG));
        helper.assertTrue(scene.tryStart(first).start() == Start.STARTED, "The first chest starts");
        Result secondStart = scene.tryStart(second);
        helper.assertTrue(secondStart.start() == Start.STARTED, "The second chest starts with its own archive, got " + secondStart);
        ProductionLedger.everyTick(helper, FINISH - 1, scene.id(), first.id(), golems, players, start);
        ProductionLedger.everyTick(helper, FINISH - 1, scene.id(), second.id(), golems, players, start);

        helper.runAfterDelay(FINISH, () -> {
            Production one = Productions.of(level, first.id()).orElseThrow();
            Production two = Productions.of(level, second.id()).orElseThrow();
            helper.assertTrue(one.stage() == Production.Stage.CRAFTING && two.stage() == Production.Stage.CRAFTING,
                    "Both productions craft, got " + one.stage() + " and " + two.stage());
            helper.assertTrue(!one.slates().equals(two.slates()), "The two productions own different slates");
            int inArchives = 0;
            for (BlockPos pos : one.slates()) {
                if (level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity slate) {
                    inArchives += slate.count(new ItemStack(Items.OAK_LOG));
                }
            }
            for (BlockPos pos : two.slates()) {
                if (level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity slate) {
                    inArchives += slate.count(new ItemStack(Items.OAK_LOG));
                }
            }
            helper.assertTrue(inArchives == 0, "No log enters either wall, got " + inArchives);
            ProductionCollectGameTests.cleanUp(level, scene.id(), first.id());
            ProductionCollectGameTests.cleanUp(level, scene.id(), second.id());
            helper.succeed();
        });
    }

    private static Container chestOf(GameTestHelper helper) {
        return (Container) helper.getLevel().getBlockEntity(helper.absolutePos(CHEST_POS));
    }
}
