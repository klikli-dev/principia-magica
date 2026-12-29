// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftStage;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.WorkshopRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards.PartResult;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;

/**
 * Gametests of what a workshop's golems craft from when they have no run open: their own tablet first, then the written tablets of the loaded
 * shelves of their workshop, with the status when there is neither, the shelf tablets a run keeps when they are taken off the shelf, and the cache
 * of the shelves' recipes, which follows shelf and link changes.
 */
public class WorkshopRecipeGameTests {
    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 0);
    private static final BlockPos SHELF_POS = new BlockPos(6, 2, 0);

    /**
     * A golem connected to a board, with the shelf linked as a part of its workshop. The player owns both.
     */
    static Workshop workshopWithShelf(GameTestHelper helper, GolemEntity golem, ServerPlayer player) {
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        WorkshopLinkGameTests.placeShelf(helper, SHELF_POS);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(SHELF_POS), golem) == PartResult.LINKED, "The shelf links");
        return WorkshopBoards.at(level, board).orElseThrow();
    }

    static TabletShelfBlockEntity shelf(GameTestHelper helper) {
        return (TabletShelfBlockEntity) helper.getLevel().getBlockEntity(helper.absolutePos(SHELF_POS));
    }

    private static Optional<GolemStatus> setupProblem(GameTestHelper helper, GolemEntity golem) {
        return PrincipiaMagicaRegistries.GOLEM_JOB.get(CraftingJob.KEY).orElseThrow().value().setupProblem(helper.getLevel(), golem);
    }

    /**
     * On a workshop board, the shelf's tablet comes first, even when the golem also holds a tablet for the same recipe.
     * Removing the shelf tablet leaves the golem's own tablet as the source.
     */
    public static void ownTabletThenShelf(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        ServerLevel level = helper.getLevel();
        Workshop workshop = workshopWithShelf(helper, golem, player);
        shelf(helper).addTablet(CraftingGameTests.torchTablet(helper));

        WorkshopRecipes.Source fromShelf = WorkshopRecipes.sourceFor(level, golem).orElseThrow();
        helper.assertTrue(fromShelf.shelf().equals(Optional.of(helper.absolutePos(SHELF_POS))),
                "The shelf's tablet comes first in the workshop pool, it came from " + fromShelf.shelf());
        TabletRecipe resolvedShelf = (TabletRecipe) fromShelf.recipe();
        helper.assertTrue(resolvedShelf.result().is(Items.TORCH) && resolvedShelf.recipe().isPresent(),
                "The shelf's tablet is resolved to its recipe, it is " + resolvedShelf);
        helper.assertTrue(WorkshopRecipes.shelfTablets(level, workshop).size() == 1, "The workshop caches the one resolved shelf tablet");

        shelf(helper).takeLastTablet();
        WorkshopRecipes.Source own = WorkshopRecipes.sourceFor(level, golem).orElseThrow();
        helper.assertTrue(own.shelf().isEmpty(), "Without the shelf tablet the golem uses its own tablet, it came from " + own.shelf());
        helper.succeed();
    }

    /**
     * A golem with no tablet of its own, whose workshop's shelf holds one, has no recipe problem: the status is not "no recipe" nor "recipe gone".
     */
    public static void golemWithoutTabletCraftsFromItsShelf(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), ItemStack.EMPTY);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        workshopWithShelf(helper, golem, player);
        shelf(helper).addTablet(CraftingGameTests.torchTablet(helper));

        Optional<GolemStatus> problem = setupProblem(helper, golem);
        helper.assertTrue(problem.isEmpty() || (problem.get() != GolemStatus.NO_RECIPE && problem.get() != GolemStatus.RECIPE_GONE),
                "A shelf with a tablet is a recipe, the problem is " + problem);
        helper.succeed();
    }

    /**
     * No tablet anywhere is "no recipe". A blank tablet is no recipe either, while a golem whose tablets have gone bad reports "recipe gone".
     */
    public static void noTabletIsNoRecipe(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        GolemEntity empty = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), ItemStack.EMPTY);
        helper.assertTrue(setupProblem(helper, empty).orElse(null) == GolemStatus.NO_RECIPE, "A golem with no tablet has no recipe, it is " + setupProblem(helper, empty));

        GolemEntity blank = CraftingGameTests.craftingGolem(helper, new BlockPos(0, 2, 2), List.of(), new ItemStack(ItemRegistry.RECIPE_TABLET.get()));
        helper.assertTrue(setupProblem(helper, blank).orElse(null) == GolemStatus.NO_RECIPE,
                "A blank tablet has no recipe, it is " + setupProblem(helper, blank));
        helper.succeed();
    }

    /**
     * A tablet taken off the shelf while a run crafts from it does not end the run: the run holds its own copy of the tablet.
     */
    public static void shelfTabletTakenMidRunKeepsTheRun(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), ItemStack.EMPTY);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        ServerLevel level = helper.getLevel();
        Workshop workshop = workshopWithShelf(helper, golem, player);
        shelf(helper).addTablet(CraftingGameTests.torchTablet(helper));

        WorkshopRecipe fromShelf = WorkshopRecipes.sourceFor(level, golem).orElseThrow().recipe();
        CraftRun run = new CraftRun(CraftStage.GATHER, new CraftPurpose.Stock(helper.absolutePos(BOARD_POS)), fromShelf, 2);
        golem.setCraftRun(run);

        ItemStack taken = shelf(helper).takeLastTablet();
        helper.assertTrue(!taken.isEmpty(), "The shelf had a tablet to take");
        helper.assertTrue(run.equals(golem.getCraftRun()), "A shelf tablet taken mid-run keeps the run, it is " + golem.getCraftRun());
        helper.assertTrue(WorkshopRecipes.shelfTablets(level, WorkshopBoards.at(level, helper.absolutePos(BOARD_POS)).orElse(workshop)).isEmpty(),
                "The shelf's cache follows the shelf, it still holds a tablet");
        helper.succeed();
    }

    /**
     * The cache follows the shelf's tablets, the link of the shelf and a reload: a tablet added or taken shows at once, and so does an unlink.
     */
    public static void cacheFollowsShelfAndLinks(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS, List.of(), ItemStack.EMPTY);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        ServerLevel level = helper.getLevel();
        BlockPos board = helper.absolutePos(BOARD_POS);
        workshopWithShelf(helper, golem, player);

        helper.assertTrue(WorkshopRecipes.shelfTablets(level, WorkshopBoards.at(level, board).orElseThrow()).isEmpty(), "An empty shelf has no tablets");
        shelf(helper).addTablet(CraftingGameTests.torchTablet(helper));
        helper.assertTrue(WorkshopRecipes.shelfTablets(level, WorkshopBoards.at(level, board).orElseThrow()).size() == 1, "An added tablet shows at once");
        shelf(helper).takeLastTablet();
        helper.assertTrue(WorkshopRecipes.shelfTablets(level, WorkshopBoards.at(level, board).orElseThrow()).isEmpty(), "A taken tablet goes at once");

        shelf(helper).addTablet(CraftingGameTests.torchTablet(helper));
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(SHELF_POS), null) == PartResult.UNLINKED, "The board unlinks the shelf");
        helper.assertTrue(WorkshopRecipes.shelfTablets(level, WorkshopBoards.at(level, board).orElseThrow()).isEmpty(), "An unlinked shelf is no source");

        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(SHELF_POS), null) == PartResult.LINKED, "The board links the shelf again");
        WorkshopRecipes.invalidateAll();
        helper.assertTrue(WorkshopRecipes.shelfTablets(level, WorkshopBoards.at(level, board).orElseThrow()).size() == 1,
                "After a reload the shelf's tablet resolves again");
        helper.succeed();
    }
}
