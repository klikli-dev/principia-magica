// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopProductions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLimits;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlan;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlanner;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The adapter from a real workshop to the production planner: a golem with its tablet and a chest of stock. The single-step plan must take the same
 * items as the golem's ingredients for one craft, which is what the crafting planner takes today.
 */
public final class WorkshopProductionGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos CHEST_POS = new BlockPos(2, 2, 0);
    private static final BlockPos BOARD_POS = new BlockPos(4, 2, 0);
    private static final BlockPos FURNACE_POS = new BlockPos(6, 2, 0);
    private static final Identifier FURNACE_ID = Identifier.fromNamespaceAndPath("minecraft", "furnace");

    private WorkshopProductionGameTests() {
    }

    /**
     * The torch tablet of a golem with coal and sticks in a chest. The plan for one craft takes what the ingredients take, item for item, and it is
     * complete. The work it takes is logged, for the cost of a typical plan.
     */
    public static void workshopSingleStepMatchesIngredients(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack tablet = CraftingGameTests.torchTablet(helper);
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.COAL, 8), new ItemStack(Items.STICK, 2));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS,
                List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH)), tablet);
        Workplace workplace = golem.getWorkplace(level).orElseThrow();
        TabletRecipe recipe = RecipeTabletItem.recipeOf(tablet);

        List<CraftPlanning.Ingredient> ingredients = CraftPlanning.ingredientsOf(level, golem, workplace, recipe, 1);
        helper.assertTrue(ingredients.size() == 2, "A torch takes coal and a stick, got " + ingredients.size());

        ProductionPlanner.Result result = WorkshopProductions.plan(level, golem, workplace, new ItemStack(Items.TORCH), 4, 1);
        ProductionPlan plan = result.plan();
        helper.assertTrue(plan.outcome() == ProductionPlan.Outcome.COMPLETE, "One craft of torches is complete from the chest, got " + plan.outcome()
                + " missing " + plan.missing());
        helper.assertTrue(plan.steps().size() == 1 && plan.steps().get(0).crafts() == 1, "One craft is one step, got " + plan.steps());

        for (CraftPlanning.Ingredient ingredient : ingredients) {
            int planned = count(plan.raw(), ingredient.example().getItem());
            helper.assertTrue(planned == ingredient.available(), "The plan takes " + planned + " of " + ingredient.example().getItem()
                    + " but the ingredients take " + ingredient.available());
        }

        LOGGER.info("Workshop production, one torch craft from a chest: {} units of work, bound {}", result.work(), ProductionLimits.DEFAULT_WORK);
        helper.assertTrue(result.work() <= ProductionLimits.DEFAULT_WORK, "The plan stays within its work bound, spent " + result.work());
        helper.succeed();
    }

    /**
     * A target that no tablet of the workshop makes, with nothing in the chest: the plan is missing it, and names it.
     */
    public static void workshopMissingItemIsNamed(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ItemStack tablet = CraftingGameTests.torchTablet(helper);
        StorageGameTests.chest(helper, CHEST_POS);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS,
                List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH)), tablet);
        Workplace workplace = golem.getWorkplace(level).orElseThrow();

        ProductionPlan plan = WorkshopProductions.plan(level, golem, workplace, new ItemStack(Items.DIAMOND), 2, 1).plan();
        helper.assertTrue(plan.outcome() == ProductionPlan.Outcome.MISSING, "Diamonds are missing, got " + plan.outcome());
        helper.assertTrue(count(plan.missing(), Items.DIAMOND) == 2, "Two diamonds are missing, got " + plan.missing());
        helper.succeed();
    }

    /**
     * A chest of planks from logs, in a real workshop: the planks tablet is on the shelf, the chest tablet is on the golem, and two logs are in the
     * chest. The plan is two steps, logs to planks and planks to the chest, and it takes the two logs. The chest keeps its logs and the shelf keeps its
     * tablet: planning changes nothing.
     */
    public static void workshopTwoStepsFromLogsToChest(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.OAK_LOG, 2));
        ItemStack chestTablet = CraftingGameTests.tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, null,
                Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS,
                List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH)), chestTablet);
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopRecipeGameTests.workshopWithShelf(helper, golem, player);
        WorkshopRecipeGameTests.shelf(helper).addTablet(CraftingGameTests.tablet(helper, Items.OAK_LOG, null, null, null, null, null, null, null, null));
        Workplace workplace = golem.getWorkplace(level).orElseThrow();

        ProductionPlan plan = WorkshopProductions.plan(level, golem, workplace, new ItemStack(Items.CHEST), 1, 2).plan();
        helper.assertTrue(plan.outcome() == ProductionPlan.Outcome.COMPLETE, "Two logs make a chest in two steps, got " + plan.outcome() + " missing "
                + plan.missing());
        // The eight cells each take one plank, so the planks come from two crafts, which the plan keeps as two steps: the depth is two.
        int planksCrafts = plan.steps().stream().filter(step -> step.recipe().contains("oak_planks")).mapToInt(step -> step.crafts()).sum();
        helper.assertTrue(plan.depth() == 2 && planksCrafts == 2 && plan.steps().size() == 3,
                "The chest is made from two planks crafts made from logs, got " + plan.steps());
        helper.assertTrue(count(plan.raw(), Items.OAK_LOG) == 2, "The plan takes the two logs, got " + plan.raw());
        helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.OAK_LOG) == 2, "The chest keeps its two logs");
        helper.assertTrue(WorkshopRecipeGameTests.shelf(helper).tabletCount() == 1, "The shelf keeps its planks tablet");
        helper.succeed();
    }

    /**
     * A chest of any planks: the chest's tablet names oak planks, and the chest holds eight birch planks. The plan takes the birch planks, and makes
     * no step from logs, since the cells take any planks in stock.
     */
    public static void workshopTagCellTakesAnyPlanks(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.BIRCH_PLANKS, 8));
        ItemStack chestTablet = CraftingGameTests.tablet(helper, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, null,
                Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS, Items.OAK_PLANKS);
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS,
                List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH)), chestTablet);
        Workplace workplace = golem.getWorkplace(level).orElseThrow();

        ProductionPlan plan = WorkshopProductions.plan(level, golem, workplace, new ItemStack(Items.CHEST), 1, 1).plan();
        helper.assertTrue(plan.outcome() == ProductionPlan.Outcome.COMPLETE, "Birch planks make the chest, got " + plan.outcome() + " missing "
                + plan.missing());
        helper.assertTrue(plan.steps().size() == 1, "The chest is one step, got " + plan.steps());
        helper.assertTrue(count(plan.raw(), Items.BIRCH_PLANKS) == 8, "The plan takes eight birch planks, got " + plan.raw());
        helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.BIRCH_PLANKS) == 8, "The chest keeps its planks");
        helper.succeed();
    }

    /**
     * Glass is a machine recipe: two sand in a furnace, with the golem's own machine tablet. With no furnace marked for the workshop there is no
     * method for it, so glass is missing and no sand is planned. Once a furnace is marked, the same plan is complete: one smelting step with the two sand.
     */
    public static void workshopMachineRecipeNeedsMarkedFurnace(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.SAND, 6));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS,
                List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH)), glassTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        Workplace workplace = golem.getWorkplace(level).orElseThrow();

        ProductionPlan unmarked = WorkshopProductions.plan(level, golem, workplace, new ItemStack(Items.GLASS), 1, 1).plan();
        helper.assertTrue(unmarked.outcome() == ProductionPlan.Outcome.MISSING, "Glass needs a marked furnace, the plan is " + unmarked.outcome());
        helper.assertTrue(count(unmarked.missing(), Items.GLASS) == 1, "One glass is missing without a furnace, it is " + unmarked.missing());
        helper.assertTrue(count(unmarked.raw(), Items.SAND) == 0, "No sand is planned without a furnace, it is " + unmarked.raw());

        WorkshopMachineGameTests.placeFurnace(helper, FURNACE_POS);
        helper.assertTrue(WorkshopBoards.togglePart(player, level, board, helper.absolutePos(FURNACE_POS), golem) == WorkshopBoards.PartResult.LINKED,
                "The furnace is marked");

        ProductionPlan marked = WorkshopProductions.plan(level, golem, workplace, new ItemStack(Items.GLASS), 1, 1).plan();
        helper.assertTrue(marked.outcome() == ProductionPlan.Outcome.COMPLETE, "With a marked furnace glass is complete, it is " + marked.outcome()
                + " missing " + marked.missing());
        helper.assertTrue(marked.steps().size() == 1 && marked.steps().get(0).crafts() == 1, "Glass is one smelting step, it is " + marked.steps());
        helper.assertTrue(count(marked.raw(), Items.SAND) == 2, "The step takes the two sand, it takes " + count(marked.raw(), Items.SAND));
        helper.succeed();
    }

    /**
     * A shelf of the workshop that lies outside the loaded area is not read. The workshop keeps a shelf far away, which no chunk loads: the torch
     * plan is the same as it is without that shelf, and it is complete from the golem's own tablet and the chest.
     */
    public static void workshopUnloadedShelfIsNotRead(GameTestHelper helper) {
        StorageGameTests.buildFloor(helper);
        ServerLevel level = helper.getLevel();
        StorageGameTests.chest(helper, CHEST_POS, new ItemStack(Items.COAL, 8), new ItemStack(Items.STICK, 2));
        GolemEntity golem = CraftingGameTests.craftingGolem(helper, GOLEM_POS,
                List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.BOTH)), CraftingGameTests.torchTablet(helper));
        ServerPlayer player = WorkshopLinkGameTests.owner(helper, golem);
        WorkshopLinkGameTests.placeBoard(helper, BOARD_POS);
        BlockPos board = helper.absolutePos(BOARD_POS);
        helper.assertTrue(WorkshopLinkGameTests.connectForTest(player, level, board, golem) == WorkshopBoards.ConnectResult.CONNECTED, "The golem connects to the board");
        Workplace workplace = golem.getWorkplace(level).orElseThrow();
        ProductionPlan before = WorkshopProductions.plan(level, golem, workplace, new ItemStack(Items.TORCH), 4, 1).plan();
        helper.assertTrue(before.outcome() == ProductionPlan.Outcome.COMPLETE, "Torches are complete before the far shelf, it is " + before.outcome());

        BlockPos far = new BlockPos(0, 2, 100_000);
        helper.assertTrue(!level.isLoaded(far), "The far shelf lies in a chunk that is not loaded");
        Workshop workshop = WorkshopBoards.at(level, board).orElseThrow();
        Workshops.of(level).update(workshop.id(), found -> {
            List<WorkshopPart> parts = new ArrayList<>(found.parts());
            parts.add(new WorkshopPart(far, PartKind.SHELF));
            return found.withParts(parts);
        });

        ProductionPlan after = WorkshopProductions.plan(level, golem, workplace, new ItemStack(Items.TORCH), 4, 1).plan();
        // ItemStack has no value equality, so the plans are compared by their printed form, which names every step and amount.
        helper.assertTrue(after.outcome() == before.outcome() && String.valueOf(after.raw()).equals(String.valueOf(before.raw()))
                        && String.valueOf(after.steps()).equals(String.valueOf(before.steps())),
                "The unloaded shelf changes nothing, the plan is " + after.steps() + " and was " + before.steps());
        helper.succeed();
    }

    /**
     * The glass tablet: a machine recipe, two sand in a furnace, written on a recipe tablet.
     */
    private static ItemStack glassTablet(GameTestHelper helper) {
        MachineRecipe glass = new MachineRecipe(FURNACE_ID, List.of(new MachineRecipe.Input(new ItemStack(Items.SAND), 2)),
                new ItemStack(Items.GLASS), Optional.empty(), Optional.empty());
        ItemStack tablet = new ItemStack(ItemRegistry.RECIPE_TABLET.get());
        helper.assertTrue(RecipeTabletItem.writeMachine(tablet, glass), "The machine recipe is valid and written");
        return tablet;
    }

    private static int count(List<Amount> amounts, Item item) {
        int total = 0;
        for (Amount amount : amounts) {
            if (amount.item().getItem() == item) {
                total += amount.count();
            }
        }
        return total;
    }
}
