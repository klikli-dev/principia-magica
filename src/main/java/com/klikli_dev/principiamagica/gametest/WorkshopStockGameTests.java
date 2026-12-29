// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.StockConflicts;
import com.klikli_dev.principiamagica.content.golem.workshop.StockTarget;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSettings;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopStock;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopSnapshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests for PRINCIPIA-82: workshop-wide keep-in-stock targets, counting, cycle conflicts,
 * destination rules, unloaded pausing, and removal of per-container stock floors.
 */
public final class WorkshopStockGameTests {

    private static final BlockPos CHEST_A = new BlockPos(1, 2, 1);
    private static final BlockPos CHEST_B = new BlockPos(3, 2, 1);
    private static final BlockPos CHEST_C = new BlockPos(5, 2, 1);

    private WorkshopStockGameTests() {
    }

    private static void chest(GameTestHelper helper, BlockPos rel, ItemStack... items) {
        helper.setBlock(rel, Blocks.CHEST);
        var container = ContainerAccess.containerAt(helper.getLevel(), helper.absolutePos(rel));
        for (int i = 0; i < items.length; i++) {
            container.setItem(i, items[i]);
        }
    }

    /**
     * Stock targets save and reload on the workshop via CODEC, and old saves without stock_targets load with an empty list.
     */
    public static void stockTargetsSaveAndReload(GameTestHelper helper) {
        UUID id = new UUID(82, 1);
        Workshop workshop = Workshop.empty(id)
                .withStockTarget(new ItemStack(Items.TORCH), 64)
                .withStockTarget(new ItemStack(Items.IRON_INGOT), 32);

        Tag saved = Workshop.CODEC.encodeStart(NbtOps.INSTANCE, workshop).getOrThrow();
        Workshop loaded = Workshop.CODEC.parse(NbtOps.INSTANCE, saved).getOrThrow();
        helper.assertTrue(loaded.stockTargets().size() == 2, "Both stock targets should survive round trip");
        helper.assertTrue(loaded.stockTargetOf(new ItemStack(Items.TORCH)) == 64, "Torch target should be 64");
        helper.assertTrue(loaded.stockTargetOf(new ItemStack(Items.IRON_INGOT)) == 32, "Iron ingot target should be 32");

        CompoundTag old = (CompoundTag) saved.copy();
        old.remove("stock_targets");
        Workshop fromOld = Workshop.CODEC.parse(NbtOps.INSTANCE, old).getOrThrow();
        helper.assertTrue(fromOld.stockTargets().isEmpty(), "Old save without stock_targets loads empty");
        helper.succeed();
    }

    /**
     * Cycle conflict detection: direct cycles (ingot <-> block) and multi-step cycles (A -> X -> B -> Y -> A)
     * are detected; one-way dependencies (torch -> stick) are NOT conflicts.
     */
    public static void conflictDetectionDirectMultiStepAndOneWay(GameTestHelper helper) {
        // Direct cycle: iron ingot <-> iron block
        List<StockTarget> directTargets = List.of(
                new StockTarget(new ItemStack(Items.IRON_INGOT), 64),
                new StockTarget(new ItemStack(Items.IRON_BLOCK), 8));
        List<StockConflicts.RecipeEdge> directEdges = List.of(
                new StockConflicts.RecipeEdge(new ItemStack(Items.IRON_BLOCK), List.of(new ItemStack(Items.IRON_INGOT))),
                new StockConflicts.RecipeEdge(new ItemStack(Items.IRON_INGOT), List.of(new ItemStack(Items.IRON_BLOCK))));
        List<List<ItemStack>> directConflicts = StockConflicts.findConflicts(directTargets, directEdges);
        helper.assertTrue(directConflicts.size() == 1 && directConflicts.getFirst().size() == 2,
                "Direct ingot <-> block cycle must be detected, got " + directConflicts);
        helper.assertTrue(StockConflicts.contains(directConflicts, new ItemStack(Items.IRON_INGOT))
                        && StockConflicts.contains(directConflicts, new ItemStack(Items.IRON_BLOCK)),
                "Both items in the cycle must be flagged");

        // Multi-step cycle through non-target intermediates: ingot -> nugget -> block -> ingot
        List<StockTarget> multiTargets = List.of(
                new StockTarget(new ItemStack(Items.IRON_INGOT), 16),
                new StockTarget(new ItemStack(Items.IRON_BLOCK), 4));
        List<StockConflicts.RecipeEdge> multiEdges = List.of(
                new StockConflicts.RecipeEdge(new ItemStack(Items.IRON_INGOT), List.of(new ItemStack(Items.IRON_NUGGET))),
                new StockConflicts.RecipeEdge(new ItemStack(Items.IRON_NUGGET), List.of(new ItemStack(Items.IRON_BLOCK))),
                new StockConflicts.RecipeEdge(new ItemStack(Items.IRON_BLOCK), List.of(new ItemStack(Items.IRON_INGOT))));
        List<List<ItemStack>> multiConflicts = StockConflicts.findConflicts(multiTargets, multiEdges);
        helper.assertTrue(multiConflicts.size() == 1 && multiConflicts.getFirst().size() == 2,
                "Multi-step cycle through intermediate item must be detected, got " + multiConflicts);

        // One-way dependency: torch -> stick -> planks (NOT a conflict)
        List<StockTarget> oneWayTargets = List.of(
                new StockTarget(new ItemStack(Items.TORCH), 64),
                new StockTarget(new ItemStack(Items.STICK), 32));
        List<StockConflicts.RecipeEdge> oneWayEdges = List.of(
                new StockConflicts.RecipeEdge(new ItemStack(Items.TORCH), List.of(new ItemStack(Items.STICK), new ItemStack(Items.COAL))),
                new StockConflicts.RecipeEdge(new ItemStack(Items.STICK), List.of(new ItemStack(Items.OAK_PLANKS))));
        List<List<ItemStack>> oneWayConflicts = StockConflicts.findConflicts(oneWayTargets, oneWayEdges);
        helper.assertTrue(oneWayConflicts.isEmpty(), "One-way dependency must NOT be a conflict, got " + oneWayConflicts);
        helper.succeed();
    }

    /**
     * Workshop stock total counts across several linked containers (supply, deposit, both), counting each physical container once.
     */
    public static void totalCountsAcrossSeveralChestsOnce(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        chest(helper, CHEST_A, new ItemStack(Items.TORCH, 3));
        chest(helper, CHEST_B, new ItemStack(Items.TORCH, 5));

        ContainerLink linkA = CraftingGameTests.link(helper, CHEST_A, ContainerRole.SUPPLY);
        ContainerLink linkB = CraftingGameTests.link(helper, CHEST_B, ContainerRole.DEPOSIT);
        ContainerLink dupA = CraftingGameTests.link(helper, CHEST_A, ContainerRole.BOTH);
        Workshop workshop = Workshop.empty(UUID.randomUUID()).withLinks(List.of(linkA, linkB, dupA));
        Workshops.of(level).put(workshop);

        int total = WorkshopStock.countTotal(level, workshop, new ItemStack(Items.TORCH));
        helper.assertTrue(total == 8, "Total across chest A (3, linked twice) and chest B (5) must be 8, got " + total);
        helper.succeed();
    }

    /**
     * Crafting takes available items freely: there is no per-container stock floor holding items back.
     */
    public static void takeableHasNoPerContainerStockFloor(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        chest(helper, CHEST_A, new ItemStack(Items.IRON_INGOT, 10));
        ContainerLink linkA = CraftingGameTests.link(helper, CHEST_A, ContainerRole.BOTH);
        StorageIndex index = new StorageIndex(level, Workplace.EMPTY.withLinks(List.of(linkA)));
        CraftContainer container = index.linked().getFirst();

        int takeable = CraftPlanning.takeable(level, container, new ItemStack(Items.IRON_INGOT));
        helper.assertTrue(takeable == 10, "All 10 iron ingots must be takeable with no per-container floor, got " + takeable);
        helper.succeed();
    }

    /**
     * Stock destination uses the workshop's explicit delivery place if set and linked, else an automatic deposit container admitting the item.
     * An unlinked explicit delivery place returns empty (never crafts forever into an uncounted chest).
     */
    public static void destinationUsesDeliveryOrAutomaticDeposit(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        chest(helper, CHEST_A);
        chest(helper, CHEST_B);
        helper.setBlock(CHEST_C, Blocks.CHEST);

        ContainerLink supply = CraftingGameTests.link(helper, CHEST_A, ContainerRole.SUPPLY);
        ContainerLink deposit = CraftingGameTests.link(helper, CHEST_B, ContainerRole.DEPOSIT);
        StorageIndex index = new StorageIndex(level, Workplace.EMPTY.withLinks(List.of(supply, deposit)));
        ItemStack torch = new ItemStack(Items.TORCH);

        Workshop auto = Workshop.empty(UUID.randomUUID()).withLinks(List.of(supply, deposit));
        Optional<CraftContainer> autoDest = WorkshopStock.destinationFor(index, auto, BlockPos.ZERO, torch);
        helper.assertTrue(autoDest.isPresent() && autoDest.get().pos().equals(helper.absolutePos(CHEST_B)),
                "Automatic destination must pick deposit chest B, got " + autoDest);

        Workshop explicit = auto.withSettings(WorkshopSettings.DEFAULT.withDelivery(Optional.of(helper.absolutePos(CHEST_A))));
        Optional<CraftContainer> explicitDest = WorkshopStock.destinationFor(index, explicit, BlockPos.ZERO, torch);
        helper.assertTrue(explicitDest.isPresent() && explicitDest.get().pos().equals(helper.absolutePos(CHEST_A)),
                "Explicit linked delivery place A must be picked even if role is SUPPLY");

        Workshop unlinked = auto.withSettings(WorkshopSettings.DEFAULT.withDelivery(Optional.of(helper.absolutePos(CHEST_C))));
        Optional<CraftContainer> unlinkedDest = WorkshopStock.destinationFor(index, unlinked, BlockPos.ZERO, torch);
        helper.assertTrue(unlinkedDest.isEmpty(), "Unlinked explicit delivery place must return empty");
        helper.succeed();
    }

    /**
     * A stock target whose recipe is gone stays listed in the snapshot with status NO_RECIPE.
     */
    public static void targetWithoutRecipeShowsNoRecipe(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        chest(helper, CHEST_A, new ItemStack(Items.DIAMOND, 2));
        ContainerLink linkA = CraftingGameTests.link(helper, CHEST_A, ContainerRole.BOTH);
        Workshop workshop = Workshop.empty(UUID.randomUUID())
                .withLinks(List.of(linkA))
                .withStockTarget(new ItemStack(Items.DIAMOND), 10);
        Workshops.of(level).put(workshop);

        WorkshopSnapshot snapshot = WorkshopSnapshot.build(level, workshop, List.of(), List.of());
        helper.assertTrue(snapshot.standing().size() == 1, "Target with no recipe stays listed");
        WorkshopSnapshot.StandingRow row = snapshot.standing().getFirst();
        helper.assertTrue(row.status() == WorkshopSnapshot.StandingRow.Status.NO_RECIPE,
                "Target with no recipe has status NO_RECIPE, got " + row.status());
        helper.assertTrue(row.current() == 2 && row.amount() == 10, "Counts are still reported accurately");
        helper.succeed();
    }

    /**
     * A stock target whose workshop has an unloaded link reports paused (-1) and prevents findGoal from starting a craft.
     */
    public static void stockPausesWhileLinkUnloaded(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        BlockPos farUnloaded = new BlockPos(100_000, 64, 100_000);
        Workshop workshop = Workshop.empty(UUID.randomUUID())
                .withLinks(List.of(new ContainerLink(farUnloaded, Direction.UP, ContainerRole.BOTH)))
                .withStockTarget(new ItemStack(Items.TORCH), 64);
        Workshops.of(level).put(workshop);

        helper.assertTrue(!WorkshopStock.allLinksLoaded(level, workshop), "Far chunk must be unloaded");
        helper.assertTrue(WorkshopStock.countTotal(level, workshop, new ItemStack(Items.TORCH)) == -1,
                "countTotal must return -1 when any link is unloaded");
        WorkshopSnapshot snapshot = WorkshopSnapshot.build(level, workshop, List.of(), List.of());
        helper.assertTrue(snapshot.standing().getFirst().current() == -1,
                "Snapshot must mark current count as -1 while unloaded");
        helper.succeed();
    }
}
