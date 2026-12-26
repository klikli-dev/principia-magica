// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCrafts;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Gametests of the work mat for single-step crafts: a golem crafts at a free mat of its workshop and beside its chest otherwise, and one mat serves
 * one golem at a time, whether it makes a single craft or the crafts of a production.
 */
public class SingleCraftMatGameTests {
    private static final BlockPos SECOND_GOLEM_POS = new BlockPos(0, 2, 4);
    private static final BlockPos STOCK_POS = new BlockPos(2, 2, 2);
    private static final BlockPos SECOND_STOCK_POS = new BlockPos(4, 2, 4);

    /** A golem of a workshop with a mat sits at the mat for every craft. */
    public static void singleCraftAtTheMat(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = logScene(helper, 4);
        keepPlanks(helper, scene, STOCK_POS, 16);
        linkMat(helper, scene);
        boolean[] sat = new boolean[2];
        helper.onEachTick(() -> watch(helper, scene.golem(), sat));
        helper.runAfterDelay(599, () -> {
            helper.assertTrue(planks(helper) == 16, "All planks are made, got " + planks(helper));
            helper.assertTrue(sat[0] && !sat[1], "Every craft is at the mat, never beside the chest");
            helper.succeed();
        });
    }

    /** Without a mat the golem sits beside the chest. */
    public static void singleCraftWithoutAMat(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = logScene(helper, 4);
        keepPlanks(helper, scene, STOCK_POS, 16);
        boolean[] sat = new boolean[2];
        helper.onEachTick(() -> watch(helper, scene.golem(), sat));
        helper.runAfterDelay(599, () -> {
            helper.assertTrue(planks(helper) == 16, "All planks are made, got " + planks(helper));
            helper.assertTrue(!sat[0] && sat[1], "Every craft is beside the chest");
            helper.succeed();
        });
    }

    /** Two golems and one mat: one crafts at the mat, the other beside the chest, and neither waits. */
    public static void twoGolemsShareOneMat(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = logScene(helper, 64);
        // Two containers to fill, so each golem has a run of its own
        keepPlanks(helper, scene, STOCK_POS, 64);
        keepPlanks(helper, scene, SECOND_STOCK_POS, 64);
        linkMat(helper, scene);
        GolemEntity second = secondGolem(helper, scene);
        boolean[] together = {false};
        helper.onEachTick(() -> {
            boolean first = atMat(helper, scene.golem());
            boolean other = atMat(helper, second);
            helper.assertTrue(!(first && other), "Only one golem has the mat at a time");
            together[0] |= first && atChest(helper, second) || other && atChest(helper, scene.golem());
        });
        helper.runAfterDelay(599, () -> {
            helper.assertTrue(together[0], "One golem crafts at the mat while the other crafts beside the chest");
            helper.succeed();
        });
    }

    /** A mat that is broken under a craft leaves the golem to finish beside the chest. */
    public static void brokenMatMovesTheCraft(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = logScene(helper, 4);
        keepPlanks(helper, scene, STOCK_POS, 16);
        linkMat(helper, scene);
        boolean[] broken = {false};
        boolean[] atChestAfter = {false};
        helper.onEachTick(() -> {
            if (!broken[0] && atMat(helper, scene.golem())) {
                helper.setBlock(ProductionStartGameTests.matPos(), Blocks.AIR);
                broken[0] = true;
            } else if (broken[0]) {
                atChestAfter[0] |= atChest(helper, scene.golem());
            }
        });
        helper.runAfterDelay(599, () -> {
            helper.assertTrue(broken[0], "The golem sat at the mat");
            helper.assertTrue(atChestAfter[0], "It crafts beside the chest afterwards");
            helper.assertTrue(planks(helper) == 16, "All planks are made, got " + planks(helper));
            helper.succeed();
        });
    }

    /**
     * A production holds the only mat: the single craft goes beside the chest. Once the production ends, the single craft takes the mat, and a new
     * production cannot claim it.
     */
    public static void productionAndSingleCraftShareTheMat(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 64));
        ProductionStartGameTests.linkSilo(helper, scene);
        linkMat(helper, scene);
        // The producer only claims by hand: it never acts on its own
        GolemEntity producer = scene.golem();
        producer.setNoAi(true);
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(scene.level()).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest starts");
        // The logs are put into the silo by hand: the production crafts from them at once
        ProductionStartGameTests.silo(helper).insert(new ItemStack(Items.OAK_LOG, 2), 2);
        helper.assertTrue(Productions.collect(scene.level(), order.id(), new ItemStack(Items.OAK_LOG), 2) == 2, "The logs are collected");
        Productions.enableCraftingFor(scene.id());
        helper.assertTrue(ProductionCrafts.claim(scene.level(), producer, scene.workshop()).isPresent(), "The production claims the mat");

        keepPlanks(helper, scene, STOCK_POS, 200);
        GolemEntity single = secondGolem(helper, scene);
        boolean[] sat = new boolean[2];
        helper.onEachTick(() -> {
            if (Productions.of(scene.level(), order.id()).isPresent()) {
                watch(helper, single, sat);
            }
        });
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(sat[1] && !sat[0], "While the production holds the mat, the single craft is beside the chest");
            Productions.end(scene.level(), order.id());
            Workshops.of(scene.level()).update(scene.id(), workshop -> workshop.withOrders(List.of()));
        });
        boolean[] claimed = {false};
        helper.onEachTick(() -> {
            if (!claimed[0] && helper.getTick() > 220 && atMat(helper, single)) {
                claimed[0] = true;
                helper.assertTrue(ProductionCrafts.freeMat(scene.level(), scene.workshop(), producer).isEmpty(),
                        "A production gets no mat that a single craft holds");
            }
        });
        helper.runAfterDelay(599, () -> {
            helper.assertTrue(claimed[0], "The single craft takes the mat once the production ends");
            helper.succeed();
        });
    }

    private static ProductionStartGameTests.Scene logScene(GameTestHelper helper, int logs) {
        return ProductionStartGameTests.scene(helper, false,
                CraftingGameTests.tablet(helper, Items.OAK_LOG, null, null, null, null, null, null, null, null), new ItemStack(Items.OAK_LOG, logs));
    }

    /** The mat stands past the edge of the scene's floor, so it gets a floor of its own around it. */
    private static void linkMat(GameTestHelper helper, ProductionStartGameTests.Scene scene) {
        for (BlockPos pos : BlockPos.betweenClosed(ProductionStartGameTests.matPos().offset(-1, -1, -1), ProductionStartGameTests.matPos().offset(1, -1, 1))) {
            helper.setBlock(pos.immutable(), Blocks.STONE);
        }
        ProductionStartGameTests.linkMat(helper, scene);
    }

    /** A deposit chest that keeps the number of planks, linked to the scene's golems: what a golem with a planks tablet fills. */
    private static void keepPlanks(GameTestHelper helper, ProductionStartGameTests.Scene scene, BlockPos pos, int target) {
        CraftingGameTests.sortedChest(helper, pos, CraftingGameTests.stock(new Item[]{Items.OAK_PLANKS}, target));
        ContainerLink link = CraftingGameTests.link(helper, pos, ContainerRole.DEPOSIT);
        scene.golem().updateWorkplace(workplace -> workplace.withLinks(Stream.concat(workplace.links().stream(), Stream.of(link)).toList()));
    }

    private static GolemEntity secondGolem(GameTestHelper helper, ProductionStartGameTests.Scene scene) {
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, SECOND_GOLEM_POS,
                List.of(CraftingGameTests.link(helper, ProductionStartGameTests.chestPos(), ContainerRole.BOTH)),
                CraftingGameTests.tablet(helper, Items.OAK_LOG, null, null, null, null, null, null, null, null));
        golem.setOwnerUUID(scene.player().getUUID());
        helper.assertTrue(WorkshopBoards.connect(scene.player(), scene.level(), scene.board(), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The second golem connects");
        return golem;
    }

    private static void watch(GameTestHelper helper, GolemEntity golem, boolean[] sat) {
        sat[0] |= atMat(helper, golem);
        sat[1] |= atChest(helper, golem);
    }

    private static boolean atMat(GameTestHelper helper, GolemEntity golem) {
        return crafting(golem, helper.absolutePos(ProductionStartGameTests.matPos()));
    }

    private static boolean atChest(GameTestHelper helper, GolemEntity golem) {
        return crafting(golem, helper.absolutePos(STOCK_POS)) || crafting(golem, helper.absolutePos(SECOND_STOCK_POS));
    }

    private static boolean crafting(GolemEntity golem, BlockPos target) {
        return golem.getTask().type() == GolemTask.TaskType.CRAFT && golem.getTask().target().equals(Optional.of(target));
    }

    private static int planks(GameTestHelper helper) {
        return CraftingGameTests.countIn(helper, STOCK_POS, Items.OAK_PLANKS);
    }
}
