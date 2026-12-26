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
