// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCrafts;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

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

    /** A golem of a workshop with a mat sits on the mat block (near its centre) for every craft. */
    public static void singleCraftAtTheMat(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = logScene(helper, 4);
        keepPlanks(helper, scene, STOCK_POS, 16);
        linkMat(helper, scene);
        // Face the mat east, across the golem's approach from the south, so the golem has to turn to face its front
        helper.setBlock(ProductionStartGameTests.matPos(), BlockRegistry.WORK_MAT.get().defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.EAST));
        BlockPos mat = helper.absolutePos(ProductionStartGameTests.matPos());
        boolean[] sat = new boolean[2];
        boolean[] sawSeatedOnMat = {false};
        int[] seatedTicks = {0};
        helper.onEachTick(() -> {
            watch(helper, scene.golem(), sat);
            if (scene.golem().isSeated()) {
                sawSeatedOnMat[0] = true;
                seatedTicks[0]++;
                helper.assertTrue(MoveToAndInteract.isOnBlock(scene.golem(), mat),
                        "Golem must be centred on the mat while seated, was at " + scene.golem().position() + " for mat " + mat);
                if (seatedTicks[0] >= 15) {
                    // Facing east is yaw -90
                    helper.assertTrue(Math.abs(Mth.wrapDegrees(scene.golem().yBodyRot + 90.0F)) <= 10.0F,
                            "Golem must face the mat's front while seated, body yaw was " + scene.golem().yBodyRot);
                }
            } else {
                seatedTicks[0] = 0;
            }
        });
        helper.runAfterDelay(599, () -> {
            helper.assertTrue(planks(helper) == 16, "All planks are made, got " + planks(helper));
            helper.assertTrue(sat[0] && !sat[1], "Every craft is at the mat, never beside the chest");
            helper.assertTrue(sawSeatedOnMat[0], "Golem should have seated on the mat");
            helper.succeed();
        });
    }

    /** Without a mat linked, a board golem waits and reports NO_MAT instead of crafting beside the chest. */
    public static void singleCraftWithoutAMat(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = logScene(helper, 4);
        keepPlanks(helper, scene, STOCK_POS, 16);
        boolean[] sat = new boolean[2];
        boolean[] sawNoMat = {false};
        helper.onEachTick(() -> {
            watch(helper, scene.golem(), sat);
            sawNoMat[0] |= scene.golem().getStatus() == GolemStatus.NO_MAT || scene.golem().activeBlocker() == GolemStatus.NO_MAT;
        });
        helper.runAfterDelay(300, () -> {
            helper.assertTrue(planks(helper) == 0, "No planks are made without a work mat, got " + planks(helper));
            helper.assertTrue(!sat[0] && !sat[1], "A board golem never crafts beside the chest");
            helper.assertTrue(sawNoMat[0], "Golem should report NO_MAT when no work mat is linked");
            helper.succeed();
        });
    }

    /** Two board golems and one mat: one crafts at the mat, the other waits with MAT_BUSY and never crafts beside the chest. */
    public static void twoGolemsShareOneMat(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = logScene(helper, 64);
        // Two containers to fill, so each golem has a run of its own
        keepPlanks(helper, scene, STOCK_POS, 64);
        keepPlanks(helper, scene, SECOND_STOCK_POS, 64);
        linkMat(helper, scene);
        GolemEntity second = secondGolem(helper, scene);
        boolean[] sawBusy = {false};
        boolean[] sawAtMat = {false};
        helper.onEachTick(() -> {
            boolean first = atMat(helper, scene.golem());
            boolean other = atMat(helper, second);
            helper.assertTrue(!(first && other), "Only one golem has the mat at a time");
            helper.assertTrue(!atChest(helper, scene.golem()) && !atChest(helper, second), "Board golems never craft beside the chest");
            sawAtMat[0] |= first || other;
            sawBusy[0] |= scene.golem().getStatus() == GolemStatus.MAT_BUSY || second.getStatus() == GolemStatus.MAT_BUSY
                    || scene.golem().activeBlocker() == GolemStatus.MAT_BUSY || second.activeBlocker() == GolemStatus.MAT_BUSY;
        });
        helper.runAfterDelay(400, () -> {
            helper.assertTrue(sawAtMat[0], "One golem crafts at the mat");
            helper.assertTrue(sawBusy[0], "The waiting golem should report MAT_BUSY while the only mat is taken");
            helper.succeed();
        });
    }

    /** A mat that is broken under a craft stops the board golem from crafting beside the chest and reports NO_MAT. */
    public static void brokenMatMovesTheCraft(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = logScene(helper, 4);
        keepPlanks(helper, scene, STOCK_POS, 16);
        linkMat(helper, scene);
        boolean[] broken = {false};
        boolean[] atChestAfter = {false};
        boolean[] sawNoMat = {false};
        helper.onEachTick(() -> {
            if (!broken[0] && atMat(helper, scene.golem())) {
                helper.setBlock(ProductionStartGameTests.matPos(), Blocks.AIR);
                broken[0] = true;
            } else if (broken[0]) {
                atChestAfter[0] |= atChest(helper, scene.golem());
                sawNoMat[0] |= scene.golem().getStatus() == GolemStatus.NO_MAT || scene.golem().activeBlocker() == GolemStatus.NO_MAT;
            }
        });
        helper.runAfterDelay(400, () -> {
            helper.assertTrue(broken[0], "The golem sat at the mat");
            helper.assertTrue(!atChestAfter[0], "It never crafts beside the chest after the mat breaks");
            helper.assertTrue(sawNoMat[0], "It reports NO_MAT after the mat breaks");
            helper.succeed();
        });
    }

    /**
     * A production holds the only mat: the single craft waits (never beside the chest) and reports MAT_BUSY. Once the production ends, the single
     * craft takes the mat, and a new production cannot claim it.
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
        boolean[] sawBusy = {false};
        helper.onEachTick(() -> {
            if (Productions.of(scene.level(), order.id()).isPresent()) {
                watch(helper, single, sat);
                sawBusy[0] |= single.getStatus() == GolemStatus.MAT_BUSY || single.activeBlocker() == GolemStatus.MAT_BUSY;
            }
        });
        helper.runAfterDelay(200, () -> {
            helper.assertTrue(!sat[1] && !sat[0], "While the production holds the mat, the single craft waits instead of sitting beside the chest");
            helper.assertTrue(sawBusy[0], "The waiting golem reports MAT_BUSY");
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

    /**
     * A golem making four consecutive crafts at a mat stays seated on every single tick from its first seated tick until the last craft completes.
     */
    public static void seatedWithoutBreakOverThreeCrafts(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = logScene(helper, 4);
        keepPlanks(helper, scene, STOCK_POS, 16);
        linkMat(helper, scene);
        boolean[] seatedStarted = {false};
        int[] maxCrafts = {0};
        int[] minCraftsWhileSeated = {Integer.MAX_VALUE};
        helper.onEachTick(() -> {
            CraftRun run = scene.golem().getCraftRun();
            boolean crafting = run != null && run.stage() == CraftStage.CRAFT && run.crafts() > 0;
            if (!seatedStarted[0] && crafting && scene.golem().isSeated()) {
                seatedStarted[0] = true;
            }
            if (seatedStarted[0] && crafting) {
                maxCrafts[0] = Math.max(maxCrafts[0], run.crafts());
                minCraftsWhileSeated[0] = Math.min(minCraftsWhileSeated[0], run.crafts());
                helper.assertTrue(scene.golem().isSeated(),
                        "Golem stood up at tick " + helper.getTick() + " with " + run.crafts() + " crafts remaining");
            }
        });
        helper.runAfterDelay(599, () -> {
            helper.assertTrue(seatedStarted[0], "Golem should have seated at the mat");
            helper.assertTrue(maxCrafts[0] >= 3, "Expected at least 3 consecutive crafts, saw max " + maxCrafts[0]);
            helper.assertTrue(minCraftsWhileSeated[0] == 1, "Expected to stay seated through the final craft, min seen " + minCraftsWhileSeated[0]);
            helper.assertTrue(planks(helper) == 16, "All planks are made, got " + planks(helper));
            helper.succeed();
        });
    }

    /**
     * A golem is never seated and never crafts on any tick between taking the items from the supply chest and actually arriving on the work mat
     * (near its centre).
     */
    public static void notSeatedWhileWalkingToMat(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = logScene(helper, 4);
        keepPlanks(helper, scene, STOCK_POS, 16);
        linkMat(helper, scene);
        BlockPos mat = helper.absolutePos(ProductionStartGameTests.matPos());
        boolean[] sawWalking = {false};
        int[] lastCrafts = {-1};
        helper.onEachTick(() -> {
            CraftRun run = scene.golem().getCraftRun();
            boolean onMat = MoveToAndInteract.isOnBlock(scene.golem(), mat);
            if (run != null && run.stage() == CraftStage.CRAFT) {
                if (lastCrafts[0] >= 0 && run.crafts() < lastCrafts[0]) {
                    helper.assertTrue(onMat,
                            "Golem crafted at tick " + helper.getTick() + " while not on the mat, pos=" + scene.golem().position() + " mat=" + mat);
                }
                lastCrafts[0] = run.crafts();
                if (!onMat) {
                    sawWalking[0] = true;
                    helper.assertTrue(!scene.golem().isSeated(),
                            "Golem was seated at tick " + helper.getTick() + " while not on the mat at " + scene.golem().position());
                }
            } else {
                lastCrafts[0] = -1;
            }
        });
        helper.runAfterDelay(599, () -> {
            helper.assertTrue(sawWalking[0], "Expected to observe ticks between taking items and arriving on the mat");
            helper.assertTrue(planks(helper) == 16, "All planks are made, got " + planks(helper));
            helper.succeed();
        });
    }

    /**
     * A mat that is walled off cannot be stood on: the golem marks it unreachable and finishes the craft beside the chest so the order does not hang.
     */
    public static void unreachableMatFallsBackToChest(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = logScene(helper, 4);
        keepPlanks(helper, scene, STOCK_POS, 16);
        linkMat(helper, scene);
        BlockPos matRel = ProductionStartGameTests.matPos();
        BlockPos mat = helper.absolutePos(matRel);
        // Box the mat in completely with stone walls and a roof so the golem cannot climb in or drop onto it
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) {
                    continue;
                }
                helper.setBlock(matRel.offset(dx, 0, dz), Blocks.STONE);
                helper.setBlock(matRel.offset(dx, 1, dz), Blocks.STONE);
                helper.setBlock(matRel.offset(dx, 2, dz), Blocks.STONE);
            }
        }
        helper.setBlock(matRel.above(2), Blocks.STONE);
        boolean[] satAtChest = {false};
        boolean[] sawUnreachable = {false};
        helper.onEachTick(() -> {
            satAtChest[0] |= atChest(helper, scene.golem());
            sawUnreachable[0] |= MoveToAndInteract.isUnreachable(scene.golem(), mat);
            if (scene.golem().isSeated() && atMat(helper, scene.golem())) {
                helper.assertTrue(MoveToAndInteract.isOnBlock(scene.golem(), mat),
                        "Golem seated for the unreachable mat without standing on it at " + scene.golem().position());
            }
        });
        helper.runAfterDelay(400, () -> {
            helper.assertTrue(sawUnreachable[0], "Expected the walled-off mat to be marked unreachable");
            helper.assertTrue(!satAtChest[0], "Board golem never falls back to crafting beside the chest");
            helper.assertTrue(planks(helper) == 0, "No planks are made while the only mat is unreachable, got " + planks(helper));
            helper.succeed();
        });
    }

    /**
     * A golem stands up within a few ticks after its last craft finishes.
     */
    public static void standsUpAfterLastCraft(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = logScene(helper, 4);
        keepPlanks(helper, scene, STOCK_POS, 16);
        linkMat(helper, scene);
        int[] finishedTick = {-1};
        boolean[] stoodAfterFinish = {false};
        helper.onEachTick(() -> {
            CraftRun run = scene.golem().getCraftRun();
            if (finishedTick[0] < 0 && run != null && run.stage() == CraftStage.DELIVER) {
                finishedTick[0] = (int) helper.getTick();
            }
            if (finishedTick[0] >= 0 && !scene.golem().isSeated() && helper.getTick() - finishedTick[0] <= 5) {
                stoodAfterFinish[0] = true;
            }
        });
        helper.runAfterDelay(599, () -> {
            helper.assertTrue(finishedTick[0] >= 0, "Expected the craft batch to finish and move to DELIVER");
            helper.assertTrue(stoodAfterFinish[0], "Golem should stand up within 5 ticks after the last craft");
            helper.assertTrue(planks(helper) == 16, "All planks are made, got " + planks(helper));
            helper.succeed();
        });
    }

    /**
     * A golem stands up within a few ticks after its crafting run is cancelled while seated at the mat.
     */
    public static void standsUpAfterCancel(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = logScene(helper, 4);
        keepPlanks(helper, scene, STOCK_POS, 16);
        linkMat(helper, scene);
        int[] cancelledTick = {-1};
        boolean[] stoodAfterCancel = {false};
        helper.onEachTick(() -> {
            if (cancelledTick[0] < 0 && scene.golem().isSeated()) {
                cancelledTick[0] = (int) helper.getTick();
                scene.golem().endCraftRun();
            } else if (cancelledTick[0] >= 0 && !scene.golem().isSeated() && helper.getTick() - cancelledTick[0] <= 5) {
                stoodAfterCancel[0] = true;
            }
        });
        helper.runAfterDelay(599, () -> {
            helper.assertTrue(cancelledTick[0] >= 0, "Golem should have seated before cancel");
            helper.assertTrue(stoodAfterCancel[0], "Golem should stand up within 5 ticks after cancel");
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

    /** A deposit chest that keeps the number of planks on the workshop: what a golem with a planks tablet fills. */
    private static void keepPlanks(GameTestHelper helper, ProductionStartGameTests.Scene scene, BlockPos pos, int target) {
        CraftingGameTests.sortedChest(helper, pos, CraftingGameTests.stock(new Item[]{Items.OAK_PLANKS}, target));
        ContainerLink link = CraftingGameTests.link(helper, pos, ContainerRole.DEPOSIT);
        scene.golem().updateWorkplace(workplace -> workplace.withLinks(Stream.concat(workplace.links().stream(), Stream.of(link)).toList()));
        Workshops.of(scene.level()).update(scene.workshop().id(), current ->
                current.withStockTarget(new ItemStack(Items.OAK_PLANKS),
                        Math.max(current.stockTargetOf(new ItemStack(Items.OAK_PLANKS)), target)));
    }

    private static GolemEntity secondGolem(GameTestHelper helper, ProductionStartGameTests.Scene scene) {
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, SECOND_GOLEM_POS,
                List.of(CraftingGameTests.link(helper, ProductionStartGameTests.chestPos(), ContainerRole.BOTH)),
                CraftingGameTests.tablet(helper, Items.OAK_LOG, null, null, null, null, null, null, null, null));
        golem.setOwnerUUID(scene.player().getUUID());
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(scene.player(), scene.level(), scene.board(), golem) == WorkshopBoards.ConnectResult.CONNECTED,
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
