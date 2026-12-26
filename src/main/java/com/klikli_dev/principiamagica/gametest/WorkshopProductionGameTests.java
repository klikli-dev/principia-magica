// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopProductions;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLimits;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlan;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlanner;
import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;

import java.util.List;

/**
 * The adapter from a real workshop to the production planner: a golem with its tablet and a chest of stock. The single-step plan must take the same
 * items as the golem's ingredients for one craft, which is what the crafting planner takes today.
 */
public final class WorkshopProductionGameTests {

    private static final Logger LOGGER = LogUtils.getLogger();

    private static final BlockPos GOLEM_POS = new BlockPos(0, 2, 0);
    private static final BlockPos CHEST_POS = new BlockPos(2, 2, 0);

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
                List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.SORTED)), tablet);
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
                List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.SORTED)), tablet);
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
                List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.SORTED)), chestTablet);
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
                List.of(CraftingGameTests.link(helper, CHEST_POS, ContainerRole.SORTED)), chestTablet);
        Workplace workplace = golem.getWorkplace(level).orElseThrow();

        ProductionPlan plan = WorkshopProductions.plan(level, golem, workplace, new ItemStack(Items.CHEST), 1, 1).plan();
        helper.assertTrue(plan.outcome() == ProductionPlan.Outcome.COMPLETE, "Birch planks make the chest, got " + plan.outcome() + " missing "
                + plan.missing());
        helper.assertTrue(plan.steps().size() == 1, "The chest is one step, got " + plan.steps());
        helper.assertTrue(count(plan.raw(), Items.BIRCH_PLANKS) == 8, "The plan takes eight birch planks, got " + plan.raw());
        helper.assertTrue(CraftingGameTests.countIn(helper, CHEST_POS, Items.BIRCH_PLANKS) == 8, "The chest keeps its planks");
        helper.succeed();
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
