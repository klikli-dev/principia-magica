// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the container roles of crafting golems: ingredients come from supply containers, results go into deposit containers, leftovers go back
 * into supply containers, and both does both.
 */
public class CraftRoleGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos NEAR_POS = new BlockPos(2, 2, 0);
    private static final BlockPos FAR_POS = new BlockPos(4, 2, 0);
    private static final BlockPos OTHER_POS = new BlockPos(2, 2, 2);
    private static final BlockPos SUPPLY_POS = new BlockPos(4, 2, 2);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 4);
    private static final BlockPos SORTER_POS = new BlockPos(0, 2, 4);

    private static Workshop boardTarget(GameTestHelper helper, GolemEntity golem, Item item, int amount) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        BlockPos board = helper.absolutePos(BOARD_POS);
        WorkshopLinkGameTests.connectForTest(player, level, board, golem);
        WorkshopLinkGameTests.addMat(helper, board, new BlockPos(0, 2, 2));
        Workshop workshop = WorkshopBoards.at(level, board).orElseThrow();
        if (amount > 0) {
            Workshops.of(level).update(workshop.id(), w -> w.withStockTarget(new ItemStack(item), amount));
        }
        return Workshops.of(level).get(workshop.id()).orElseThrow();
    }

    /**
     * Ingredients leave the supply chest, the torches go into the deposit chest up to the workshop stock target, and nothing else moves.
     */
    public static void resultsGoFromSupplyToDeposit(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, NEAR_POS, new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        CraftingGameTests.sortedChest(helper, FAR_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 8));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(CraftingGameTests.link(helper, NEAR_POS, ContainerRole.SUPPLY),
                CraftingGameTests.link(helper, FAR_POS, ContainerRole.DEPOSIT)), CraftingGameTests.torchTablet(helper));
        boardTarget(helper, golem, Items.TORCH, 8);

        helper.succeedWhen(() -> {
            helper.assertTrue(CraftingGameTests.countIn(helper, FAR_POS, Items.TORCH) == 8, "The deposit chest holds the eight torches, it holds "
                    + CraftingGameTests.countIn(helper, FAR_POS, Items.TORCH));
            helper.assertTrue(CraftingGameTests.countIn(helper, NEAR_POS, Items.COAL) == 14 && CraftingGameTests.countIn(helper, NEAR_POS, Items.STICK) == 14,
                    "Two coal and two sticks leave the supply chest, it holds " + CraftingGameTests.countIn(helper, NEAR_POS, Items.COAL) + " coal and "
                            + CraftingGameTests.countIn(helper, NEAR_POS, Items.STICK) + " sticks");
            helper.assertTrue(CraftingGameTests.countIn(helper, NEAR_POS, Items.TORCH) == 0, "No torch goes into the supply chest");
        });
    }

    /**
     * A deposit chest is no source: with the ingredients in it only, the golem reports a missing ingredient and takes nothing.
     */
    public static void depositIsNoSource(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        CraftingGameTests.sortedChest(helper, FAR_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 8),
                new ItemStack(Items.COAL, 16), new ItemStack(Items.STICK, 16));
        StorageGameTests.chest(helper, NEAR_POS);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(CraftingGameTests.link(helper, NEAR_POS, ContainerRole.SUPPLY),
                CraftingGameTests.link(helper, FAR_POS, ContainerRole.DEPOSIT)), CraftingGameTests.torchTablet(helper));
        boardTarget(helper, golem, Items.TORCH, 8);

        helper.runAfterDelay(300, () -> {
            helper.assertTrue(golem.getStatus() == GolemStatus.MISSING_INGREDIENT, "The golem lacks its ingredients, got " + golem.getStatus());
            helper.assertTrue(CraftingGameTests.countIn(helper, FAR_POS, Items.COAL) == 16 && CraftingGameTests.countIn(helper, FAR_POS, Items.STICK) == 16,
                    "Nothing leaves the deposit chest");
            helper.assertTrue(golem.getPouch().isEmpty(), "The pouch is empty");
            helper.succeed();
        });
    }

    /**
     * The status names the role that is missing: supply first, then deposit. One link for both is enough.
     */
    public static void statusNamesTheMissingRole(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        StorageGameTests.chest(helper, NEAR_POS);
        StorageGameTests.chest(helper, FAR_POS);
        ItemStack tablet = CraftingGameTests.torchTablet(helper);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), tablet);

        expect(helper, golem, List.of(), Optional.of(GolemStatus.NO_SUPPLY));
        expect(helper, golem, List.of(CraftingGameTests.link(helper, NEAR_POS, ContainerRole.SUPPLY)), Optional.of(GolemStatus.NO_DEPOSIT));
        expect(helper, golem, List.of(CraftingGameTests.link(helper, FAR_POS, ContainerRole.DEPOSIT)), Optional.of(GolemStatus.NO_SUPPLY));
        BlockPos matPos = new BlockPos(2, 2, 5);
        helper.setBlock(matPos, BlockRegistry.WORK_MAT.get());
        golem.setWorkstation(helper.absolutePos(matPos));
        expect(helper, golem, List.of(CraftingGameTests.link(helper, NEAR_POS, ContainerRole.SUPPLY),
                CraftingGameTests.link(helper, FAR_POS, ContainerRole.DEPOSIT)), Optional.empty());
        expect(helper, golem, List.of(CraftingGameTests.link(helper, NEAR_POS, ContainerRole.BOTH)), Optional.empty());
        helper.succeed();
    }

    private static void expect(GameTestHelper helper, GolemEntity golem, List<ContainerLink> links, Optional<GolemStatus> problem) {
        golem.updateWorkplace(workplace -> workplace.withLinks(links).markInitialized());
        Optional<GolemStatus> found = PrincipiaMagicaRegistries.GOLEM_JOB.get(CraftingJob.KEY).orElseThrow().value()
                .setupProblem(helper.getLevel(), golem);
        helper.assertTrue(found.equals(problem), "With the links " + links + " the problem is " + problem + ", got " + found);
    }

    /**
     * Where results and leftovers go on their own: results to a deposit chest whose seal admits them before one without a seal, leftovers to a supply
     * chest, first one that holds the kind, and never into a chest whose seal does not admit them. A chosen place takes them whatever its seal or role.
     */
    public static void automaticPlacesFollowRolesAndSeals(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StorageGameTests.buildFloor(helper);
        // The unsealed deposit chest is the nearest, the sealed admitting one is farther, the third refuses torches
        StorageGameTests.chest(helper, NEAR_POS);
        CraftingGameTests.sortedChest(helper, FAR_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 8));
        CraftingGameTests.sortedChest(helper, OTHER_POS, CraftingGameTests.stock(new Item[]{Items.STICK}, 0));
        StorageGameTests.chest(helper, SUPPLY_POS, new ItemStack(Items.TORCH, 1));
        List<ContainerLink> links = List.of(CraftingGameTests.link(helper, NEAR_POS, ContainerRole.DEPOSIT),
                CraftingGameTests.link(helper, FAR_POS, ContainerRole.DEPOSIT),
                CraftingGameTests.link(helper, OTHER_POS, ContainerRole.DEPOSIT),
                CraftingGameTests.link(helper, SUPPLY_POS, ContainerRole.SUPPLY));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, links, CraftingGameTests.torchTablet(helper));
        ItemStack torch = new ItemStack(Items.TORCH);
        Order order = new Order(UUID.randomUUID(), torch, 4, 0, Optional.empty(), Optional.empty(), 0L, false);

        helper.assertTrue(placeOf(helper, golem, order, Optional.empty(), torch).equals(helper.absolutePos(FAR_POS)),
                "The sealed chest that admits torches comes first, got " + placeOf(helper, golem, order, Optional.empty(), torch));
        fill(helper, FAR_POS);
        helper.assertTrue(placeOf(helper, golem, order, Optional.empty(), torch).equals(helper.absolutePos(NEAR_POS)),
                "With the sealed chest full, the chest without a seal is next, got " + placeOf(helper, golem, order, Optional.empty(), torch));
        BlockPos refusing = helper.absolutePos(OTHER_POS);
        helper.assertTrue(placeOf(helper, golem, order, Optional.of(refusing), torch).equals(refusing), "A chosen place ignores its seal");
        BlockPos supply = helper.absolutePos(SUPPLY_POS);
        helper.assertTrue(placeOf(helper, golem, order, Optional.of(supply), torch).equals(supply), "A chosen place may be a supply chest");

        List<CraftContainer> containers = new StorageIndex(level, golem.getWorkplace(level).orElseThrow()).linked();
        ItemStack coal = new ItemStack(Items.COAL, 4);
        helper.assertTrue(CraftPlanning.returnTier(level, at(helper, containers, SUPPLY_POS), torch) == 0, "A supply chest that holds the kind is first");
        helper.assertTrue(CraftPlanning.returnTier(level, at(helper, containers, SUPPLY_POS), coal) == 1, "Then any supply chest");
        helper.assertTrue(CraftPlanning.returnTier(level, at(helper, containers, OTHER_POS), coal) == CraftPlanning.NO_TIER,
                "A seal that does not admit the item is never picked");
        helper.assertTrue(CraftPlanning.returnToStorage(level, containers, coal) == 4, "All coal goes back");
        helper.assertTrue(CraftingGameTests.countIn(helper, SUPPLY_POS, Items.COAL) == 4, "The coal goes to the supply chest");
        fill(helper, SUPPLY_POS);
        helper.assertTrue(CraftPlanning.returnToStorage(level, containers, coal) == 4, "With the supply chest full, the coal goes to a deposit chest");
        helper.assertTrue(CraftingGameTests.countIn(helper, NEAR_POS, Items.COAL) == 4, "It is the chest without a seal");
        helper.succeed();
    }

    private static BlockPos placeOf(GameTestHelper helper, GolemEntity golem, Order order, Optional<BlockPos> delivery, ItemStack result) {
        return CraftPlanning.deliveryFor(helper.getLevel(), golem, golem.getWorkplace(helper.getLevel()).orElseThrow(), order, delivery, result)
                .map(CraftContainer::pos).orElse(BlockPos.ZERO);
    }

    private static CraftContainer at(GameTestHelper helper, List<CraftContainer> containers, BlockPos rel) {
        BlockPos pos = helper.absolutePos(rel);
        return containers.stream().filter(container -> container.pos().equals(pos)).findFirst().orElseThrow();
    }

    /**
     * Fills every empty slot of the chest, and every stack, with dirt, so nothing more fits.
     */
    private static void fill(GameTestHelper helper, BlockPos rel) {
        Container chest = (Container) helper.getLevel().getBlockEntity(helper.absolutePos(rel));
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            ItemStack stack = chest.getItem(slot);
            if (stack.isEmpty()) {
                chest.setItem(slot, new ItemStack(Items.DIRT, 64));
            } else {
                stack.setCount(stack.getMaxStackSize());
            }
        }
    }

    /**
     * A deposit chest that keeps ten planks is also the catch-all of a storage golem. The storage golem sorts away what is above ten and no more, so
     * the crafting stops.
     */
    public static void storageGolemLeavesTheStockTarget(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        CraftingGameTests.sortedChest(helper, FAR_POS, CraftingGameTests.stock(new Item[]{Items.OAK_PLANKS}, 10));
        StorageGameTests.chest(helper, NEAR_POS, new ItemStack(Items.OAK_LOG, 8));
        StorageGameTests.chest(helper, OTHER_POS, new ItemStack(Items.OAK_PLANKS, 1));
        CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(CraftingGameTests.link(helper, NEAR_POS, ContainerRole.SUPPLY),
                        CraftingGameTests.link(helper, FAR_POS, ContainerRole.DEPOSIT)),
                CraftingGameTests.tablet(helper, Items.OAK_LOG, null, null, null, null, null, null, null, null));
        StorageGameTests.spawnStorage(helper, SORTER_POS, List.of(CraftingGameTests.link(helper, FAR_POS, ContainerRole.CATCH_ALL),
                CraftingGameTests.link(helper, OTHER_POS, ContainerRole.SORTED)), 0);

        // Three crafts make twelve planks: ten stay, two are sorted away. Checked twice, far apart: nothing more is crafted or taken
        for (int tick : new int[]{1200, 1799}) {
            helper.runAfterDelay(tick, () -> {
                int kept = CraftingGameTests.countIn(helper, FAR_POS, Items.OAK_PLANKS);
                int away = CraftingGameTests.countIn(helper, OTHER_POS, Items.OAK_PLANKS);
                int logs = CraftingGameTests.countIn(helper, NEAR_POS, Items.OAK_LOG);
                helper.assertTrue(kept == 10 && away == 3 && logs == 5,
                        "Ten planks stay, two are sorted away and three logs are used: " + kept + " kept, " + away + " sorted, " + logs + " logs");
            });
        }
        helper.runAfterDelay(1800, helper::succeed);
    }

    /**
     * One chest, linked for both, whose seal admits only the planks: the golem holds more logs than its crafts take, and no seal admits them. The
     * logs go back into the chest as the last resort, and do not stay in the pouch.
     */
    public static void leftoversGoBackDespiteTheSeal(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        CraftingGameTests.sortedChest(helper, NEAR_POS, CraftingGameTests.stock(new Item[]{Items.OAK_PLANKS}, 10), new ItemStack(Items.OAK_LOG, 8));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(CraftingGameTests.link(helper, NEAR_POS, ContainerRole.BOTH)),
                CraftingGameTests.tablet(helper, Items.OAK_LOG, null, null, null, null, null, null, null, null));
        boardTarget(helper, golem, Items.OAK_PLANKS, 10);
        golem.getPouch().insert(new ItemStack(Items.OAK_LOG, 5));

        // Ten planks take three crafts: of the thirteen logs, ten are left, all of them in the chest
        helper.succeedWhen(() -> {
            int planks = CraftingGameTests.countIn(helper, NEAR_POS, Items.OAK_PLANKS);
            int logs = CraftingGameTests.countIn(helper, NEAR_POS, Items.OAK_LOG);
            helper.assertTrue(planks >= 10, "The chest keeps its planks, it holds " + planks);
            helper.assertTrue(golem.getPouch().isEmpty(), "The golem holds nothing");
            helper.assertTrue(logs == 10, "The logs the crafts did not take are in the chest, it holds " + logs);
        });
    }

    /**
     * The stock the board shows counts every linked container with no per-container stock floor subtracted.
     */
    public static void stockCountLeavesTargets(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StorageGameTests.buildFloor(helper);
        CraftingGameTests.sortedChest(helper, FAR_POS, CraftingGameTests.stock(new Item[]{Items.TORCH}, 4), new ItemStack(Items.TORCH, 10));
        StorageGameTests.chest(helper, NEAR_POS, new ItemStack(Items.TORCH, 3));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(CraftingGameTests.link(helper, FAR_POS, ContainerRole.DEPOSIT),
                CraftingGameTests.link(helper, NEAR_POS, ContainerRole.SUPPLY)), CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        golem.setNoAi(true);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, helper.absolutePos(BOARD_POS), golem) == WorkshopBoards.ConnectResult.CONNECTED,
                "The golem connects to the board");
        Workshop workshop = WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElseThrow();
        UUID viewer = UUID.randomUUID();

        CraftableCounts.open(workshop.id(), viewer);
        for (int step = 0; step < 200 && !CraftableCounts.hasCounts(workshop.id()); step++) {
            CraftableCounts.advance(level.getServer(), 64);
        }
        int counted = CraftableCounts.countOf(workshop.id(), new ItemStack(Items.TORCH));
        CraftableCounts.close(workshop.id(), viewer);
        helper.assertTrue(counted == 13, "Ten torches and three more are thirteen with no per-container floor, the scan counted " + counted);
        helper.succeed();
    }
}
