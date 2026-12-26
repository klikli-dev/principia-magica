// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanner;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipes;
import com.klikli_dev.principiamagica.content.golem.job.crafting.WorkshopRecipe;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Cell;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Method;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLimits;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlanner;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

/**
 * The adapter from a workshop to the production planner: the stock is the pool a golem's orders see, and the methods are the recipes a workshop can
 * make from, in the order of {@link WorkshopRecipes#sourcesFor}. A tablet is a crafting method: its cells are the filled slots of its pattern, and
 * a craft passes the picks through the tablet's real recipe, see {@link #craftingCheck}. A machine recipe is a method only where a machine of the
 * workshop is marked for it, see {@link MachineBatches#markedFor}; a machine leaves no remainders.
 * <p>
 * A cell offers the stock it accepts, then every item a usable recipe makes that the cell accepts, in recipe order, see {@link #optionsOf}. The
 * options come from the recipes, never from the tag, so the planner's work is bounded by the recipes of the workshop.
 */
public final class WorkshopProductions {

    private WorkshopProductions() {
    }

    /**
     * A recipe source that the workshop can use now: its recipe, whether a machine makes it, and its ingredient cells.
     */
    private record Usable(WorkshopRecipe recipe, boolean machine, List<WorkshopRecipe.Cell> ingredients, String name) {
    }

    /**
     * Plans the amount of the target for a golem from its workshop, with the default work bound, see {@link ProductionLimits#DEFAULT_WORK}.
     *
     * @param level     the level of the golem
     * @param golem     the golem whose pouch, tablet and workshop are used
     * @param workplace the workplace the golem works at
     * @param target    the item to make, its count is ignored
     * @param amount    how many of the target to deliver
     * @param depth     the deepest step, see {@link ProductionPlanner#plan}
     * @return the plan and the work it took
     */
    public static ProductionPlanner.Result plan(ServerLevel level, GolemEntity golem, Workplace workplace, ItemStack target, int amount, int depth) {
        List<ItemStack> stock = CraftPlanning.poolOf(level, golem, workplace, target);
        return ProductionPlanner.plan(stock, methodsOf(level, golem), target, amount, depth, ProductionLimits.DEFAULT_WORK);
    }

    /**
     * The method the golem's workshop makes a recipe by, found by its name: the name of a step, see {@link #methodsOf}. Empty if the golem has no
     * usable source with that name now, so a golem only crafts a step it can resolve itself.
     */
    public static Optional<Method> methodNamed(ServerLevel level, GolemEntity golem, String name) {
        return methodsOf(level, golem).stream().filter(method -> method.id().equals(name)).findFirst();
    }

    /**
     * The methods the golem can plan with, in the order of its recipe sources. A method's name is the result's id and where its recipe comes from: the
     * shelf's position, or "own" for the golem's own tablet. The name does not depend on the golem, so two golems name a recipe the same way.
     */
    public static List<Method> methodsOf(ServerLevel level, GolemEntity golem) {
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        List<Usable> usable = new ArrayList<>();
        for (WorkshopRecipes.Source source : WorkshopRecipes.sourcesFor(level, golem)) {
            usableOf(level, workshop, source).ifPresent(usable::add);
        }

        List<ItemStack> makes = new ArrayList<>();
        for (Usable recipe : usable) {
            makes.add(recipe.recipe().result());
        }

        List<Method> methods = new ArrayList<>();
        for (Usable recipe : usable) {
            methodOf(level, recipe, makes).ifPresent(methods::add);
        }
        return methods;
    }

    /**
     * The usable form of one recipe source: empty if the source is not usable now, a machine recipe without a marked machine, or a recipe whose
     * ingredients no longer resolve.
     */
    private static Optional<Usable> usableOf(ServerLevel level, Optional<Workshop> workshop, WorkshopRecipes.Source source) {
        WorkshopRecipe recipe = source.recipe();
        boolean machine = recipe instanceof MachineRecipe;
        if (machine && (workshop.isEmpty() || MachineBatches.markedFor(level, workshop.get(), (MachineRecipe) recipe).isEmpty())) {
            return Optional.empty();
        }

        Optional<List<WorkshopRecipe.Cell>> ingredients = recipe.ingredientCells(level);
        if (ingredients.isEmpty()) {
            return Optional.empty();
        }

        String where = source.shelf().map(shelf -> Long.toString(shelf.asLong())).orElse("own");
        String name = BuiltInRegistries.ITEM.getKey(recipe.result().getItem()) + "#" + where;
        return Optional.of(new Usable(recipe, machine, ingredients.get(), name));
    }

    /**
     * The method of a usable recipe. Each cell's options are its example first, then every item the recipes make that the cell accepts.
     *
     * @param makes the results of every usable recipe, in recipe order
     */
    private static Optional<Method> methodOf(ServerLevel level, Usable usable, List<ItemStack> makes) {
        List<Cell> cells = new ArrayList<>();
        for (WorkshopRecipe.Cell ingredient : usable.ingredients()) {
            cells.add(new Cell(ingredient.wanted(), optionsOf(ingredient, makes), ingredient.perCraft(), null));
        }

        Function<List<ItemStack>, Optional<List<ItemStack>>> crafting = null;
        if (!usable.machine()) {
            if (!(usable.recipe() instanceof TabletRecipe tablet)) {
                return Optional.empty();
            }
            Optional<TabletRecipes.Resolved> resolved = TabletRecipes.stillResolves(level, tablet);
            if (resolved.isEmpty()) {
                return Optional.empty();
            }
            crafting = craftingCheck(level, tablet, resolved.get().recipe(), resolved.get().result());
        }
        return Optional.of(new Method(usable.name(), usable.machine(), cells, List.of(usable.recipe().result()), crafting));
    }

    /**
     * The options of one cell: its example first, then each made item the cell accepts, in recipe order, without repeats and within the option
     * bound. The example is kept even when no recipe makes it, so the plan names it when it is missing.
     */
    static List<ItemStack> optionsOf(WorkshopRecipe.Cell ingredient, List<ItemStack> makes) {
        List<ItemStack> options = new ArrayList<>();
        options.add(ingredient.example().copyWithCount(1));
        for (ItemStack made : makes) {
            if (options.size() >= ProductionLimits.MAX_OPTIONS) {
                break;
            }
            ItemStack item = made.copyWithCount(1);
            boolean repeated = options.stream().anyMatch(option -> ItemStack.isSameItemSameComponents(option, item));
            if (!repeated && ingredient.wanted().test(item)) {
                options.add(item);
            }
        }
        return options;
    }

    /**
     * The crafting check of a tablet: the picks, one per filled slot of the pattern in slot order, are put back into the pattern's slots, and the
     * recipe's own check decides. The outputs are the result, then the remainders of the recipe.
     */
    static Function<List<ItemStack>, Optional<List<ItemStack>>> craftingCheck(ServerLevel level, TabletRecipe tablet, CraftingRecipe recipe,
                                                                             ItemStack result) {
        CraftPlanner.Crafting check = CraftPlanning.crafting(level, recipe, result);
        List<Integer> filled = new ArrayList<>();
        for (int slot = 0; slot < tablet.pattern().size(); slot++) {
            if (!tablet.pattern().get(slot).isEmpty()) {
                filled.add(slot);
            }
        }
        return picks -> {
            List<ItemStack> grid = new ArrayList<>(tablet.pattern().size());
            for (int slot = 0; slot < tablet.pattern().size(); slot++) {
                grid.add(ItemStack.EMPTY);
            }
            for (int index = 0; index < filled.size(); index++) {
                grid.set(filled.get(index), picks.get(index));
            }
            return check.outputs(grid);
        };
    }
}
