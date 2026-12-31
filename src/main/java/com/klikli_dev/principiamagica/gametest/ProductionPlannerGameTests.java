// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.LenientLists;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Cell;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Method;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLimits;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlan;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlanner;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Step;
import com.mojang.logging.LogUtils;
import com.mojang.serialization.DataResult;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.slf4j.Logger;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The planner of a multi-step production, on pure inputs: recipes as methods, stock as stacks. Each case is a small recipe set with its expected plan;
 * the counts in the comments are the arithmetic the planner must follow.
 */
public final class ProductionPlannerGameTests {

    private ProductionPlannerGameTests() {
    }

    /**
     * A cell that takes any of the options, one per craft, with no remainder.
     */
    static Cell cell(int count, Item... options) {
        Set<Item> accepted = Set.of(options);
        List<ItemStack> stacks = new ArrayList<>();
        for (Item option : options) {
            stacks.add(new ItemStack(option));
        }
        return new Cell(stack -> accepted.contains(stack.getItem()), stacks, count, null);
    }

    /**
     * A cell of one item that leaves another item behind for each item taken, as a bucket does.
     */
    static Cell cellLeaving(Item option, Item left) {
        return new Cell(stack -> stack.getItem() == option, List.of(new ItemStack(option)), 1,
                stack -> stack.getItem() == option ? new ItemStack(left) : ItemStack.EMPTY);
    }

    /**
     * A crafting method that makes {@code perCraft} of the result, from the cells.
     */
    static Method craft(String id, Item result, int perCraft, Cell... cells) {
        return new Method(id, false, List.of(cells), List.of(new ItemStack(result, perCraft)));
    }

    /**
     * A machine method that makes one result from the cells.
     */
    static Method smelt(String id, Item result, Cell... cells) {
        return new Method(id, true, List.of(cells), List.of(new ItemStack(result)));
    }

    static ProductionPlanner.Result plan(List<ItemStack> stock, List<Method> methods, Item target, int amount, int depth) {
        return ProductionPlanner.plan(stock, methods, new ItemStack(target), amount, depth, ProductionLimits.DEFAULT_WORK);
    }

    static ItemStack stack(Item item, int count) {
        return new ItemStack(item, count);
    }

    static int count(List<Amount> amounts, Item item) {
        int total = 0;
        for (Amount amount : amounts) {
            if (amount.item().getItem() == item) {
                total += amount.count();
            }
        }
        return total;
    }

    static int raw(ProductionPlan plan, Item item) {
        return count(plan.raw(), item);
    }

    static int surplus(ProductionPlan plan, Item item) {
        return count(plan.surplus(), item);
    }

    static int missing(ProductionPlan plan, Item item) {
        return count(plan.missing(), item);
    }

    static int stepsNamed(ProductionPlan plan, String recipe) {
        int steps = 0;
        for (Step step : plan.steps()) {
            if (step.recipe().equals(recipe)) {
                steps++;
            }
        }
        return steps;
    }

    static Step stepNamed(ProductionPlan plan, String recipe) {
        for (Step step : plan.steps()) {
            if (step.recipe().equals(recipe)) {
                return step;
            }
        }
        throw new IllegalStateException("No step named " + recipe + " in " + plan);
    }

    static boolean isComplete(ProductionPlan plan) {
        return plan.outcome() == ProductionPlan.Outcome.COMPLETE;
    }

    static boolean isMissing(ProductionPlan plan) {
        return plan.outcome() == ProductionPlan.Outcome.MISSING;
    }

    /**
     * The recipes of the wood and the torch: planks from logs, sticks from planks, torches from coal and sticks.
     */
    static List<Method> woodAndTorch() {
        return List.of(
                craft("planks", Items.OAK_PLANKS, 4, cell(1, Items.OAK_LOG)),
                craft("stick", Items.STICK, 4, cell(2, Items.OAK_PLANKS)),
                craft("torch", Items.TORCH, 4, cell(1, Items.COAL), cell(1, Items.STICK)));
    }

    /**
     * Sticks and torches from logs and coal: the torch is three levels deep, the planks are made for its stick, and the planks' rounding leaves
     * surplus planks and sticks.
     */
    public static void productionSticksAndTorchesFromLogsAndCoal(GameTestHelper helper) {
        ProductionPlan plan = plan(List.of(stack(Items.OAK_LOG, 1), stack(Items.COAL, 8)), woodAndTorch(), Items.TORCH, 4, 3).plan();
        helper.assertTrue(isComplete(plan), "The torch is made from one log and coal, got " + plan.outcome() + " " + plan.missing());
        helper.assertTrue(plan.depth() == 3, "The torch is three levels deep, got " + plan.depth());
        helper.assertTrue(raw(plan, Items.OAK_LOG) == 1 && raw(plan, Items.COAL) == 1, "One log and one coal come from stock, got " + plan.raw());
        helper.assertTrue(plan.steps().size() == 3 && plan.crafts() == 3, "Planks, stick and torch are three crafts, got " + plan.steps());
        helper.assertTrue(surplus(plan, Items.OAK_PLANKS) == 2, "Four planks, two used, leave two planks, got " + plan.surplus());
        helper.assertTrue(surplus(plan, Items.STICK) == 3, "Four sticks, one used, leave three sticks, got " + plan.surplus());
        helper.succeed();
    }

    /**
     * Sticks from one log: two levels, the planks step and the stick step.
     */
    public static void productionSticksFromLogs(GameTestHelper helper) {
        ProductionPlan plan = plan(List.of(stack(Items.OAK_LOG, 1)), woodAndTorch(), Items.STICK, 4, 2).plan();
        helper.assertTrue(isComplete(plan) && plan.depth() == 2, "Sticks come from one log in two levels, got " + plan.outcome());
        helper.assertTrue(surplus(plan, Items.OAK_PLANKS) == 2, "The planks step leaves two planks, got " + plan.surplus());
        helper.succeed();
    }

    /**
     * The torch needs three levels: at depth two its planks are beyond the limit, so the planks are missing; at depth three the same stock makes it.
     */
    public static void productionTorchNeedsThreeLevels(GameTestHelper helper) {
        List<ItemStack> stock = List.of(stack(Items.OAK_LOG, 1), stack(Items.COAL, 8));
        ProductionPlan shallow = plan(stock, woodAndTorch(), Items.TORCH, 4, 2).plan();
        helper.assertTrue(isMissing(shallow), "At depth two the torch is refused, got " + shallow.outcome());
        helper.assertTrue(missing(shallow, Items.OAK_PLANKS) == 2, "The planks beyond the limit are missing, got " + shallow.missing());
        ProductionPlan deep = plan(stock, woodAndTorch(), Items.TORCH, 4, 3).plan();
        helper.assertTrue(isComplete(deep), "At depth three the torch is found, got " + deep.outcome());
        helper.succeed();
    }

    /**
     * A chest of eight planks: planks from logs are the second level, so the chest is found at depth two, and not at depth one.
     */
    public static void productionChestFromLogs(GameTestHelper helper) {
        List<Method> methods = List.of(
                craft("planks", Items.OAK_PLANKS, 4, cell(1, Items.OAK_LOG)),
                craft("chest", Items.CHEST, 1, cell(8, Items.OAK_PLANKS)));
        ProductionPlan plan = plan(List.of(stack(Items.OAK_LOG, 2)), methods, Items.CHEST, 1, 2).plan();
        helper.assertTrue(isComplete(plan) && plan.depth() == 2, "A chest is two levels deep, got " + plan.outcome());
        helper.assertTrue(raw(plan, Items.OAK_LOG) == 2, "Eight planks are two logs, got " + plan.raw());
        helper.assertTrue(surplus(plan, Items.OAK_PLANKS) == 0 && surplus(plan, Items.CHEST) == 0, "Nothing is left over, got " + plan.surplus());
        ProductionPlan one = plan(List.of(stack(Items.OAK_LOG, 2)), methods, Items.CHEST, 1, 1).plan();
        helper.assertTrue(isMissing(one) && missing(one, Items.OAK_PLANKS) == 8, "At depth one the planks are missing, got " + one.missing());
        helper.succeed();
    }

    /**
     * Iron block and ingot, each made from the other. Target block with no stock is missing the ingots; target ingots with no stock are missing the
     * block. With a stock block the ingots are made from it; with stock ingots the block is made from them. The target block is never taken from
     * stock, but a stock block may be used for the ingots that make the target.
     */
    public static void productionIronCircleBothDirections(GameTestHelper helper) {
        List<Method> methods = List.of(
                craft("iron_block", Items.IRON_BLOCK, 1, cell(9, Items.IRON_INGOT)),
                craft("iron_ingot", Items.IRON_INGOT, 9, cell(1, Items.IRON_BLOCK)));

        ProductionPlan blockNoStock = plan(List.of(), methods, Items.IRON_BLOCK, 1, 4).plan();
        helper.assertTrue(isMissing(blockNoStock) && missing(blockNoStock, Items.IRON_INGOT) == 9,
                "A block with no stock is missing its nine ingots, got " + blockNoStock.missing());

        ProductionPlan ingotNoStock = plan(List.of(), methods, Items.IRON_INGOT, 9, 4).plan();
        helper.assertTrue(isMissing(ingotNoStock) && missing(ingotNoStock, Items.IRON_BLOCK) == 1,
                "Nine ingots with no stock are missing a block, got " + ingotNoStock.missing());

        ProductionPlan ingotFromBlock = plan(List.of(stack(Items.IRON_BLOCK, 1)), methods, Items.IRON_INGOT, 9, 4).plan();
        helper.assertTrue(isComplete(ingotFromBlock) && raw(ingotFromBlock, Items.IRON_BLOCK) == 1 && ingotFromBlock.steps().size() == 1,
                "Nine ingots come from a stock block in one step, got " + ingotFromBlock.steps());

        ProductionPlan blockFromIngots = plan(List.of(stack(Items.IRON_INGOT, 9)), methods, Items.IRON_BLOCK, 1, 4).plan();
        helper.assertTrue(isComplete(blockFromIngots) && raw(blockFromIngots, Items.IRON_INGOT) == 9 && blockFromIngots.steps().size() == 1,
                "A block comes from nine stock ingots in one step, got " + blockFromIngots.steps());

        ProductionPlan blockFromOwnStock = plan(List.of(stack(Items.IRON_BLOCK, 1)), methods, Items.IRON_BLOCK, 1, 4).plan();
        helper.assertTrue(isComplete(blockFromOwnStock) && raw(blockFromOwnStock, Items.IRON_BLOCK) == 1,
                "The target block is not taken from stock, but its stock block is the ingredient of its ingots, got " + blockFromOwnStock.outcome());
        helper.succeed();
    }

    /**
     * Two recipes for the same item: the first needs an item nobody has, so the second is used.
     */
    public static void productionFirstRecipeImpossibleIsSkipped(GameTestHelper helper) {
        List<Method> methods = List.of(
                craft("needs_sand", Items.GLASS, 1, cell(1, Items.SAND)),
                craft("needs_gravel", Items.GLASS, 1, cell(1, Items.GRAVEL)));
        ProductionPlan plan = plan(List.of(stack(Items.GRAVEL, 1)), methods, Items.GLASS, 1, 2).plan();
        helper.assertTrue(isComplete(plan) && stepsNamed(plan, "needs_gravel") == 1 && stepsNamed(plan, "needs_sand") == 0,
                "The second recipe is used when the first is impossible, got " + plan.steps());
        helper.succeed();
    }

    /**
     * When no recipe can be completed, the missing items are those of the recipe that is missing the least: here one gravel, not three sand.
     */
    public static void productionLeastMissingRecipeIsReported(GameTestHelper helper) {
        List<Method> methods = List.of(
                craft("needs_three_sand", Items.GLASS, 1, cell(3, Items.SAND)),
                craft("needs_one_gravel", Items.GLASS, 1, cell(1, Items.GRAVEL)));
        ProductionPlan plan = plan(List.of(), methods, Items.GLASS, 1, 2).plan();
        helper.assertTrue(isMissing(plan) && missing(plan, Items.GRAVEL) == 1 && missing(plan, Items.SAND) == 0,
                "The recipe that is missing the least is reported, got " + plan.missing());
        helper.succeed();
    }

    /**
     * A tag of planks: stock of spruce planks is used first, and the rest comes from oak logs, the first option with a recipe. One craft takes both
     * kinds; the oak planks left over are surplus.
     */
    public static void productionTagPlanksFromLogsWithMixedStock(GameTestHelper helper) {
        List<Method> methods = List.of(
                craft("oak_planks", Items.OAK_PLANKS, 4, cell(1, Items.OAK_LOG)),
                craft("spruce_planks", Items.SPRUCE_PLANKS, 4, cell(1, Items.SPRUCE_LOG)),
                craft("stick", Items.STICK, 4, cell(2, Items.OAK_PLANKS, Items.SPRUCE_PLANKS)));
        ProductionPlan plan = plan(List.of(stack(Items.SPRUCE_PLANKS, 2), stack(Items.OAK_LOG, 1)), methods, Items.STICK, 8, 2).plan();
        helper.assertTrue(isComplete(plan), "Eight sticks come from the stock and one oak log, got " + plan.outcome() + " " + plan.missing());
        helper.assertTrue(raw(plan, Items.SPRUCE_PLANKS) == 2 && raw(plan, Items.OAK_LOG) == 1 && raw(plan, Items.SPRUCE_LOG) == 0,
                "Stock planks are taken first, got " + plan.raw());
        helper.assertTrue(stepsNamed(plan, "spruce_planks") == 0 && stepsNamed(plan, "oak_planks") == 1,
                "Oak planks are the first option with a recipe, got " + plan.steps());
        helper.assertTrue(surplus(plan, Items.OAK_PLANKS) == 2, "Four oak planks, two used, leave two, got " + plan.surplus());
        helper.succeed();
    }

    /**
     * Two branches need the same stick: the first branch makes the sticks, the second takes them from that step's surplus, so the plan has one stick
     * step and the sticks left over are surplus.
     */
    public static void productionSharedIntermediateIsOneStep(GameTestHelper helper) {
        List<Method> methods = List.of(
                craft("planks", Items.OAK_PLANKS, 4, cell(1, Items.OAK_LOG)),
                craft("stick", Items.STICK, 4, cell(2, Items.OAK_PLANKS)),
                craft("chest", Items.CHEST, 1, cell(1, Items.STICK), cell(1, Items.STICK)));
        ProductionPlan plan = plan(List.of(stack(Items.OAK_LOG, 1)), methods, Items.CHEST, 1, 3).plan();
        helper.assertTrue(isComplete(plan) && plan.depth() == 3, "The chest is three levels deep, got " + plan.outcome());
        helper.assertTrue(stepsNamed(plan, "stick") == 1, "The stick is made once for both branches, got " + plan.steps());
        helper.assertTrue(surplus(plan, Items.STICK) == 2 && surplus(plan, Items.OAK_PLANKS) == 2,
                "Four sticks and four planks, two of each used by the stick and the chest's two sticks, got " + plan.surplus());
        helper.succeed();
    }

    /**
     * Three sticks from one log: one craft makes four, so one stick is surplus.
     */
    public static void productionRoundingLeavesSurplus(GameTestHelper helper) {
        ProductionPlan plan = plan(List.of(stack(Items.OAK_PLANKS, 2)), woodAndTorch(), Items.STICK, 3, 1).plan();
        helper.assertTrue(isComplete(plan) && raw(plan, Items.OAK_PLANKS) == 2, "Two stock planks make a stick craft, got " + plan.outcome());
        helper.assertTrue(surplus(plan, Items.STICK) == 1, "Four sticks, three delivered, leave one, got " + plan.surplus());
        helper.succeed();
    }

    /**
     * A cake needs three milk buckets. Two in stock and no recipe that makes milk: the third is missing. With a recipe that fills a bucket with milk
     * and a bucket in stock, the milk is made.
     */
    public static void productionBucketsNeedRefillRecipe(GameTestHelper helper) {
        List<Method> cake = List.of(craft("cake", Items.CAKE, 1, cell(3, Items.MILK_BUCKET), cell(2, Items.SUGAR), cell(1, Items.EGG),
                cell(3, Items.WHEAT)));
        List<ItemStack> stock = List.of(stack(Items.MILK_BUCKET, 2), stack(Items.SUGAR, 2), stack(Items.EGG, 1), stack(Items.WHEAT, 3));
        ProductionPlan missing = plan(stock, cake, Items.CAKE, 1, 2).plan();
        helper.assertTrue(isMissing(missing) && missing(missing, Items.MILK_BUCKET) == 1, "A missing bucket is missing, got " + missing.missing());

        List<Method> refill = new ArrayList<>(cake);
        refill.add(craft("milk_fill", Items.MILK_BUCKET, 1, cell(1, Items.BUCKET)));
        List<ItemStack> withBucket = new ArrayList<>(stock);
        withBucket.add(stack(Items.BUCKET, 1));
        ProductionPlan filled = plan(withBucket, refill, Items.CAKE, 1, 2).plan();
        helper.assertTrue(isComplete(filled) && stepsNamed(filled, "milk_fill") == 1 && raw(filled, Items.BUCKET) == 1,
                "A bucket in stock fills the third milk, got " + filled.outcome() + " " + filled.steps());
        helper.succeed();
    }

    /**
     * A glass takes milk and leaves a bucket behind. Two glasses need two milk: one in stock, the second from a refill that needs a bucket. The
     * bucket that the first glass leaves behind is only counted after that glass, so the plan is missing the bucket.
     */
    public static void productionRemaindersCountAfterTheirStep(GameTestHelper helper) {
        List<Method> methods = List.of(
                craft("glass", Items.GLASS, 1, cellLeaving(Items.MILK_BUCKET, Items.BUCKET)),
                craft("milk_fill", Items.MILK_BUCKET, 1, cell(1, Items.BUCKET)));
        ProductionPlan plan = plan(List.of(stack(Items.MILK_BUCKET, 1)), methods, Items.GLASS, 2, 2).plan();
        helper.assertTrue(isMissing(plan) && missing(plan, Items.BUCKET) == 1,
                "The bucket of the first glass is not there for the refill, got " + plan.outcome() + " " + plan.missing());
        helper.succeed();
    }

    /**
     * A glass leaves a bucket behind, and a later step takes that bucket: the cake's bucket cell is filled from the glass step's remainder, so the plan
     * is complete with two steps, the second after the first.
     */
    public static void productionRemaindersReusedByLaterStep(GameTestHelper helper) {
        List<Method> methods = List.of(
                craft("glass", Items.GLASS, 1, cellLeaving(Items.MILK_BUCKET, Items.BUCKET)),
                craft("cake", Items.CAKE, 1, cell(1, Items.GLASS), cell(1, Items.BUCKET)));
        ProductionPlan plan = plan(List.of(stack(Items.MILK_BUCKET, 1)), methods, Items.CAKE, 1, 2).plan();
        helper.assertTrue(isComplete(plan) && plan.steps().size() == 2, "The cake uses the glass's bucket, got " + plan.outcome());
        helper.assertTrue(stepNamed(plan, "cake").after().equals(List.of(0)), "The cake waits for the glass, got " + plan.steps());
        helper.assertTrue(plan.surplus().isEmpty(), "Nothing is left over, got " + plan.surplus());
        helper.succeed();
    }

    /**
     * An iron pickaxe from raw iron and logs: the ingots are smelted, a machine step, and the sticks from planks. At depth two the sticks' planks are
     * beyond the limit; at depth three the plan is complete, with the machine step in it.
     */
    public static void productionSmeltingIsAStep(GameTestHelper helper) {
        List<Method> methods = List.of(
                smelt("smelt_iron", Items.IRON_INGOT, cell(1, Items.RAW_IRON)),
                craft("planks", Items.OAK_PLANKS, 4, cell(1, Items.OAK_LOG)),
                craft("stick", Items.STICK, 4, cell(2, Items.OAK_PLANKS)),
                craft("iron_pickaxe", Items.IRON_PICKAXE, 1, cell(3, Items.IRON_INGOT), cell(2, Items.STICK)));
        List<ItemStack> stock = List.of(stack(Items.RAW_IRON, 3), stack(Items.OAK_LOG, 2));
        ProductionPlan deep = plan(stock, methods, Items.IRON_PICKAXE, 1, 3).plan();
        helper.assertTrue(isComplete(deep) && deep.depth() == 3, "The pickaxe is found at depth three, got " + deep.outcome());
        helper.assertTrue(stepNamed(deep, "smelt_iron").machine() && deep.steps().stream().filter(Step::machine).count() == 1,
                "The smelting is one machine step, got " + deep.steps());
        helper.assertTrue(raw(deep, Items.RAW_IRON) == 3 && raw(deep, Items.OAK_LOG) == 1, "Raw iron and one log come from stock, got " + deep.raw());
        ProductionPlan shallow = plan(stock, methods, Items.IRON_PICKAXE, 1, 2).plan();
        helper.assertTrue(isMissing(shallow) && missing(shallow, Items.OAK_PLANKS) == 2, "At depth two the sticks' planks are missing, got " + shallow.missing());
        helper.succeed();
    }

    /**
     * Nothing in stock: the torch names the coal it needs and the log under its planks, the leaves where the search ends.
     */
    public static void productionNothingInStockIsMissing(GameTestHelper helper) {
        ProductionPlan plan = plan(List.of(), woodAndTorch(), Items.TORCH, 4, 3).plan();
        helper.assertTrue(isMissing(plan) && missing(plan, Items.COAL) == 1 && missing(plan, Items.OAK_LOG) == 1,
                "Coal and a log are missing, got " + plan.missing());
        helper.assertTrue(plan.steps().isEmpty() && plan.raw().isEmpty(), "A missing plan holds no steps and takes nothing");
        helper.succeed();
    }

    /**
     * The work of typical plans, logged for the report: a torch from coal and sticks, a chest from logs, and an iron pickaxe from raw iron. Each must
     * stay within the default bound, and the logs give the work each plan takes.
     */
    public static void productionWorkUnitsOfTypicalPlans(GameTestHelper helper) {
        Logger log = LogUtils.getLogger();
        List<Method> torch = List.of(craft("stick", Items.STICK, 4, cell(2, Items.OAK_PLANKS)), craft("planks", Items.OAK_PLANKS, 4, cell(1, Items.OAK_LOG)),
                craft("torch", Items.TORCH, 4, cell(1, Items.COAL), cell(1, Items.STICK)));
        ProductionPlanner.Result torchWork = plan(List.of(stack(Items.COAL, 8), stack(Items.OAK_PLANKS, 2)), torch, Items.TORCH, 4, 3);
        helper.assertTrue(isComplete(torchWork.plan()), "A torch craft from coal and planks is complete, got " + torchWork.plan().outcome());

        List<Method> chest = List.of(craft("planks", Items.OAK_PLANKS, 4, cell(1, Items.OAK_LOG)), craft("chest", Items.CHEST, 1, cell(8, Items.OAK_PLANKS)));
        ProductionPlanner.Result chestWork = plan(List.of(stack(Items.OAK_LOG, 2)), chest, Items.CHEST, 1, 2);
        helper.assertTrue(isComplete(chestWork.plan()), "A chest from two logs is complete, got " + chestWork.plan().outcome());

        List<Method> pickaxe = List.of(craft("ingot", Items.IRON_INGOT, 1, cell(1, Items.RAW_IRON)),
                craft("stick", Items.STICK, 4, cell(2, Items.OAK_PLANKS)), craft("planks", Items.OAK_PLANKS, 4, cell(1, Items.OAK_LOG)),
                craft("pickaxe", Items.IRON_PICKAXE, 1, cell(3, Items.IRON_INGOT), cell(2, Items.STICK)));
        ProductionPlanner.Result pickaxeWork = plan(List.of(stack(Items.RAW_IRON, 3), stack(Items.OAK_LOG, 2)), pickaxe, Items.IRON_PICKAXE, 1, 4);
        helper.assertTrue(isComplete(pickaxeWork.plan()), "An iron pickaxe from raw iron and logs is complete, got " + pickaxeWork.plan().outcome());

        log.info("Production work units: torch {}, chest from logs {}, iron pickaxe from raw iron {}; bound {}", torchWork.work(), chestWork.work(),
                pickaxeWork.work(), ProductionLimits.DEFAULT_WORK);
        helper.succeed();
    }

    /**
     * A chest of planks from logs with no stock. Within the depth the planks can be made from logs, so the missing items are the logs the player should
     * bring, not the planks. At depth one the planks cannot be made, so the planks themselves are named.
     */
    public static void productionMissingNamesTheLowestItems(GameTestHelper helper) {
        List<Method> methods = List.of(
                craft("planks", Items.OAK_PLANKS, 4, cell(1, Items.OAK_LOG)),
                craft("chest", Items.CHEST, 1, cell(8, Items.OAK_PLANKS)));
        ProductionPlan deep = plan(List.of(), methods, Items.CHEST, 1, 2).plan();
        helper.assertTrue(isMissing(deep) && missing(deep, Items.OAK_LOG) == 2, "Two logs are missing for the chest, got " + deep.missing());
        helper.assertTrue(missing(deep, Items.OAK_PLANKS) == 0, "The planks are not named when logs can bring them, got " + deep.missing());
        ProductionPlan shallow = plan(List.of(), methods, Items.CHEST, 1, 1).plan();
        helper.assertTrue(isMissing(shallow) && missing(shallow, Items.OAK_PLANKS) == 8, "At depth one the planks are named, got " + shallow.missing());
        helper.succeed();
    }

    /**
     * An item that no recipe makes and no stock holds is missing in full.
     */
    public static void productionNoRecipeIsMissing(GameTestHelper helper) {
        ProductionPlan plan = plan(List.of(), woodAndTorch(), Items.DIAMOND, 2, 3).plan();
        helper.assertTrue(isMissing(plan) && missing(plan, Items.DIAMOND) == 2, "Two diamonds with no recipe are missing, got " + plan.missing());
        helper.succeed();
    }

    /**
     * A huge amount is too large, and so is an amount past the bound. Neither is searched.
     */
    public static void productionHugeAmountIsTooLarge(GameTestHelper helper) {
        ProductionPlan huge = plan(List.of(stack(Items.OAK_LOG, 64), stack(Items.COAL, 64)), woodAndTorch(), Items.TORCH, 1_000_000, 3).plan();
        helper.assertTrue(huge.outcome() == ProductionPlan.Outcome.TOO_LARGE, "A million torches are too large, got " + huge.outcome());
        ProductionPlan past = plan(List.of(stack(Items.OAK_LOG, 64), stack(Items.COAL, 64)), woodAndTorch(), Items.TORCH,
                ProductionLimits.MAX_AMOUNT + 1, 3).plan();
        helper.assertTrue(past.outcome() == ProductionPlan.Outcome.TOO_LARGE, "An amount past the bound is too large, got " + past.outcome());
        helper.succeed();
    }

    /**
     * A plan that spends more work than its budget is too large, not a guess.
     */
    public static void productionWorkBoundIsTooLarge(GameTestHelper helper) {
        ProductionPlanner.Result result = ProductionPlanner.plan(List.of(stack(Items.OAK_LOG, 1), stack(Items.COAL, 8)), woodAndTorch(),
                new ItemStack(Items.TORCH), 4, 3, 5);
        helper.assertTrue(result.plan().outcome() == ProductionPlan.Outcome.TOO_LARGE, "Five units of work are not enough, got " + result.plan().outcome());
        helper.succeed();
    }

    /**
     * A hundred items, three recipes each, the first two of which need items far down the list. The chain that works is found within the work bound.
     */
    public static void productionHundredRecipesWithinWorkBound(GameTestHelper helper) {
        List<Item> items = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (item != Items.AIR && items.size() < 100) {
                items.add(item);
            }
        }
        helper.assertTrue(items.size() == 100, "There are a hundred items to plan with, got " + items.size());
        List<Method> methods = new ArrayList<>();
        for (int index = 0; index < 90; index++) {
            Item item = items.get(index);
            methods.add(craft("far_a_" + index, item, 1, cell(1, items.get(Math.min(99, index + 50)))));
            methods.add(craft("far_b_" + index, item, 1, cell(1, items.get(Math.min(99, index + 60)))));
            methods.add(craft("chain_" + index, item, 1, cell(1, items.get(index + 1))));
        }
        ProductionPlanner.Result result = ProductionPlanner.plan(List.of(stack(items.get(3), 1)), methods, new ItemStack(items.get(0)), 1, 4,
                ProductionLimits.DEFAULT_WORK);
        ProductionPlan plan = result.plan();
        helper.assertTrue(isComplete(plan) && plan.depth() == 3, "The chain is found at depth three: item 0 at one, item 1 at two, item 2 at three, got " + plan.outcome() + " at depth " + plan.depth());
        helper.assertTrue(result.work() <= ProductionLimits.DEFAULT_WORK, "The search stays within its work bound, spent " + result.work());
        helper.succeed();
    }

    /**
     * The same input gives the same plan, byte for byte in its saved form.
     */
    public static void productionIsDeterministic(GameTestHelper helper) {
        List<ItemStack> stock = List.of(stack(Items.OAK_LOG, 1), stack(Items.COAL, 8));
        Tag first = ProductionPlan.CODEC.encodeStart(NbtOps.INSTANCE, plan(stock, woodAndTorch(), Items.TORCH, 4, 3).plan()).getOrThrow();
        Tag second = ProductionPlan.CODEC.encodeStart(NbtOps.INSTANCE, plan(stock, woodAndTorch(), Items.TORCH, 4, 3).plan()).getOrThrow();
        helper.assertTrue(first.equals(second), "The same input gives the same plan");
        helper.succeed();
    }

    /**
     * A complete and a missing plan round trip their saved form unchanged.
     */
    public static void productionCodecRoundTrip(GameTestHelper helper) {
        ProductionPlan complete = plan(List.of(stack(Items.OAK_LOG, 1), stack(Items.COAL, 8)), woodAndTorch(), Items.TORCH, 4, 3).plan();
        ProductionPlan missing = plan(List.of(), woodAndTorch(), Items.TORCH, 4, 3).plan();
        for (ProductionPlan plan : List.of(complete, missing)) {
            Tag tag = ProductionPlan.CODEC.encodeStart(NbtOps.INSTANCE, plan).getOrThrow();
            ProductionPlan back = ProductionPlan.CODEC.parse(NbtOps.INSTANCE, tag).getOrThrow();
            helper.assertTrue(ProductionPlan.CODEC.encodeStart(NbtOps.INSTANCE, back).getOrThrow().equals(tag), "The plan round trips its saved form");
            helper.assertTrue(back.outcome() == plan.outcome() && back.steps().size() == plan.steps().size(), "The outcome and the steps survive");
        }
        helper.succeed();
    }

    /**
     * A damaged plan is refused on its own: a step that depends on a later one, an archive space that is not the steps', a surplus that does not balance,
     * an empty count. In a list of plans the damaged one is dropped and the others load.
     */
    public static void productionDamagedPlansAreRefused(GameTestHelper helper) {
        ProductionPlan good = plan(List.of(stack(Items.OAK_LOG, 1), stack(Items.COAL, 8)), woodAndTorch(), Items.TORCH, 4, 3).plan();
        helper.assertTrue(good.problem().isEmpty(), "The planner's plan is valid: " + good.problem());

        List<ProductionPlan> damaged = List.of(
                new ProductionPlan(good.outcome(), good.target(), good.amount(), good.depth(), good.crafts(), good.slots() + 1, good.raw(), good.steps(),
                        good.missing(), good.surplus()),
                new ProductionPlan(good.outcome(), good.target(), good.amount(), good.depth(), good.crafts(), good.slots(), good.raw(),
                        List.of(good.steps().get(2), good.steps().get(1), good.steps().get(0)), good.missing(), good.surplus()),
                new ProductionPlan(good.outcome(), good.target(), good.amount(), good.depth(), good.crafts(), good.slots(), good.raw(), good.steps(),
                        good.missing(), List.of(new Amount(new ItemStack(Items.STICK), 1))),
                new ProductionPlan(good.outcome(), good.target(), good.amount(), good.depth(), good.crafts() + 1, good.slots(), good.raw(), good.steps(),
                        good.missing(), good.surplus()));
        for (ProductionPlan bad : damaged) {
            Tag tag = ProductionPlan.CODEC.encodeStart(NbtOps.INSTANCE, bad).getOrThrow();
            helper.assertTrue(ProductionPlan.CODEC.parse(NbtOps.INSTANCE, tag).result().isEmpty(), "A damaged plan is refused: " + bad.problem());
        }

        var lenient = LenientLists.of(ProductionPlan.CODEC, "production plan");
        List<ProductionPlan> mixed = List.of(good, damaged.get(0), good);
        Tag tag = lenient.encodeStart(NbtOps.INSTANCE, mixed).getOrThrow();
        List<ProductionPlan> loaded = lenient.parse(NbtOps.INSTANCE, tag).getOrThrow();
        helper.assertTrue(loaded.size() == 2, "The damaged plan is dropped and the others load, got " + loaded.size());
        helper.succeed();
    }

    /**
     * A plan whose crafting check has many cells and many crafts walks its partition iteratively, so it does not overflow the stack.
     */
    public static void productionManyCraftingCheckCellsDoNotOverflow(GameTestHelper helper) {
        List<Cell> cells = new ArrayList<>();
        Cell planks = cell(1, Items.OAK_PLANKS);
        for (int index = 0; index < 8; index++) {
            cells.add(planks);
        }
        Method chest = new Method("chest", false, cells, List.of(new ItemStack(Items.CHEST)), picks ->
                picks.size() == 8 && picks.stream().allMatch(stack -> stack.is(Items.OAK_PLANKS))
                        ? Optional.of(List.of(new ItemStack(Items.CHEST))) : Optional.empty());
        ProductionPlan plan = plan(List.of(stack(Items.OAK_PLANKS, 2400)), List.of(chest), Items.CHEST, 300, 1).plan();
        helper.assertTrue(plan.outcome() == ProductionPlan.Outcome.COMPLETE && plan.crafts() == 300 && plan.steps().size() == 1,
                "A three hundred chest plan with an eight cell crafting check completes, got " + plan.outcome() + " with " + plan.crafts() + " crafts");
        helper.succeed();
    }

    /**
     * The compact view has the numbers of the plan.
     */
    public static void productionSummaryMatchesPlan(GameTestHelper helper) {
        ProductionPlan plan = plan(List.of(stack(Items.OAK_LOG, 1), stack(Items.COAL, 8)), woodAndTorch(), Items.TORCH, 4, 3).plan();
        ProductionPlan.Summary summary = plan.summary();
        helper.assertTrue(summary.outcome() == plan.outcome() && summary.depth() == 3 && summary.crafts() == 3 && summary.steps() == 3,
                "The summary has the outcome, the depth, the crafts and the steps, got " + summary);
        helper.assertTrue(summary.raw() == 2 && summary.missing() == 0 && summary.slots() == plan.slots(), "The raw count and the archive match, got " + summary);
        DataResult<Tag> encoded = ProductionPlan.Summary.CODEC.encodeStart(NbtOps.INSTANCE, summary);
        helper.assertTrue(encoded.result().isPresent(), "The summary has a saved form");
        helper.succeed();
    }
}
