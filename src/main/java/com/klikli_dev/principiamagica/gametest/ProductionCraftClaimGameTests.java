// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The claims of the crafting golems: once a production crafts, an idle golem claims the crafts of a ready step at a free work mat, and the claim is
 * kept in the record with the mat it holds.
 */
public final class ProductionCraftClaimGameTests {

    /** How long the production takes to collect the two logs, see {@link ProductionCollectGameTests}. */
    private static final int COLLECT_TICKS = 300;

    /** How long an idle golem takes to scan and claim once the production crafts. */
    private static final int CLAIM_TICKS = 200;

    /** How long the golem takes to collect, claim and craft the planks, two crafts with their walks. */
    private static final int CRAFT_TICKS = COLLECT_TICKS + CLAIM_TICKS + 1000;

    private ProductionCraftClaimGameTests() {
    }

    /** Ticks the claim may take after the logs are collected, before it is looked for. */
    private static final int CLAIM_SLACK_TICKS = 20;

    /** The last tick the ledger is checked on: the scene looks at its claim on the tick after it, see {@link #golemClaimsReadyCraftsAtAMat}. */
    private static final int CHECKED_UNTIL = COLLECT_TICKS + CLAIM_TICKS + CLAIM_SLACK_TICKS - 1;

    /**
     * Looks at the production of the order on every tick of the window, and hands each snapshot that exists to the callback.
     */
    static void observe(GameTestHelper helper, ServerLevel level, UUID order, int from, int to, Consumer<Production> seen) {
        for (int tick = from; tick < to; tick++) {
            helper.runAfterDelay(tick, () -> Productions.of(level, order).ifPresent(seen));
        }
    }

    /**
     * An idle golem of a crafting production claims the ready planks step at the workshop's mat: the record holds its work, at the mat, with the
     * crafts of the step.
     */
    public static void golemClaimsReadyCraftsAtAMat(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Productions.enableCraftingFor(scene.id());
        ServerLevel level = scene.level();
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        Map<Item, Integer> start = ProductionLedger.start(helper, List.of(scene.golem()), List.of(), scene.id(), List.of(Items.OAK_LOG));
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest starts");
        ProductionLedger.everyTick(helper, CHECKED_UNTIL, scene.id(), order.id(), List.of(scene.golem()), List.of(), start);

        // The first tick the production holds a claim: a production that finishes its chest is gone later on
        Production[] claimed = {null};
        observe(helper, level, order.id(), COLLECT_TICKS, COLLECT_TICKS + CLAIM_TICKS + CLAIM_SLACK_TICKS, snapshot -> {
            if (claimed[0] == null && !snapshot.working().isEmpty()) {
                claimed[0] = snapshot;
            }
        });
        helper.runAfterDelay(COLLECT_TICKS + CLAIM_TICKS + CLAIM_SLACK_TICKS, () -> {
            Production production = claimed[0];
            helper.assertTrue(production != null, "The production holds a claim once its logs are collected");
            helper.assertTrue(production.stage() == Production.Stage.CRAFTING, "The logs are collected, the production crafts, got " + production.stage());
            List<Work> working = production.working();
            helper.assertTrue(working.size() == 1, "One golem claims the crafts, got " + working.size());
            Work work = working.get(0);
            helper.assertTrue(work.golem().equals(scene.golem().getUUID()), "The scene's golem claims them");
            String recipe = production.plan().steps().get(work.step()).recipe();
            helper.assertTrue(recipe.startsWith("minecraft:oak_planks#") || recipe.startsWith("minecraft:chest#"),
                    "The claim is for a step of the plan, got " + recipe);
            helper.assertTrue(work.crafts() >= 1 && work.made() == 0, "The claim holds crafts not yet made, got " + work);
            boolean mat = Workshops.of(level).get(scene.id()).orElseThrow().parts().stream()
                    .anyMatch(part -> part.kind() == PartKind.MAT && part.pos().equals(work.mat()));
            helper.assertTrue(mat, "The claim holds the workshop's mat, got " + work.mat());
            ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }

    /**
     * A golem takes the logs out of the archive, crafts the planks at the mat and puts the planks back into the archive: once the planks step is finished,
     * the archive holds the planned planks, and the logs it took are no longer counted as collected.
     */
    public static void golemCraftsThePlanksIntoTheArchive(GameTestHelper helper) {
        ProductionStartGameTests.Scene scene = ProductionStartGameTests.chestScene(helper, new ItemStack(Items.OAK_LOG, 2));
        ProductionStartGameTests.linkArchive(helper, scene);
        ProductionStartGameTests.linkMat(helper, scene);
        Productions.enableCraftingFor(scene.id());
        ServerLevel level = scene.level();
        Order order = scene.order(new ItemStack(Items.CHEST), 1);
        Workshops.of(level).update(scene.id(), workshop -> workshop.withOrders(List.of(order)));
        Map<Item, Integer> start = ProductionLedger.start(helper, List.of(scene.golem()), List.of(), scene.id(), List.of(Items.OAK_LOG));
        helper.assertTrue(scene.tryStart(order).start() == Productions.Start.STARTED, "The chest starts");
        ProductionLedger.everyTick(helper, CRAFT_TICKS - 1, scene.id(), order.id(), List.of(scene.golem()), List.of(), start);

        // The last snapshot the production has: a production whose chest is delivered is gone after that
        Production[] last = {null};
        observe(helper, level, order.id(), COLLECT_TICKS, CRAFT_TICKS, snapshot -> last[0] = snapshot);
        helper.runAfterDelay(CRAFT_TICKS, () -> {
            Production production = last[0];
            helper.assertTrue(production != null, "The production crafts before it is gone");
            int step = -1;
            for (int index = 0; index < production.plan().steps().size(); index++) {
                if (production.plan().steps().get(index).recipe().startsWith("minecraft:oak_planks#")) {
                    step = index;
                }
            }
            helper.assertTrue(step >= 0, "The plan has a planks step");
            helper.assertTrue(production.finishedOf(step) == production.craftsOf(step),
                    "The planks step is finished, got " + production.finishedOf(step) + " of " + production.craftsOf(step));
            int logs = production.fetchedOf(new ItemStack(Items.OAK_LOG));
            helper.assertTrue(logs == 2, "The logs the crafts used are fetched, got " + logs);
            ProductionCollectGameTests.cleanUp(level, scene.id(), order.id());
            helper.succeed();
        });
    }
}
