// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.WorkshopRecipe;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Cell;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Method;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLimits;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlanner;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The adapter from a workshop to the production planner: the stock is the pool a golem's orders see, and the methods are the recipes a golem can
 * craft from, in the order of {@link WorkshopRecipes#sourcesFor}. A crafting recipe is a method that the golems craft; a machine recipe is a method
 * only where a machine of the workshop is marked for it, see {@link MachineBatches#markedFor}.
 * <p>
 * Each cell of a recipe offers its example item as its only option, so the multi-step search crafts the example and nothing else. A tag cell with
 * several craftable items is therefore planned from its example only, see the notes of the production package.
 */
public final class WorkshopProductions {

    private WorkshopProductions() {
    }

    /**
     * Plans the amount of the target for a golem from its workshop, with the default work bound, see {@link ProductionLimits#DEFAULT_WORK}.
     *
     * @param level  the level of the golem
     * @param golem  the golem whose pouch, tablet and workshop are used
     * @param target the item to make, its count is ignored
     * @param amount how many of the target to deliver
     * @param depth  the deepest step, see {@link ProductionPlanner#plan}
     * @return the plan and the work it took
     */
    public static ProductionPlanner.Result plan(ServerLevel level, GolemEntity golem, Workplace workplace, ItemStack target, int amount, int depth) {
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        List<Method> methods = new ArrayList<>();
        List<WorkshopRecipes.Source> sources = WorkshopRecipes.sourcesFor(level, golem);
        for (int index = 0; index < sources.size(); index++) {
            methodOf(level, workshop, sources.get(index).recipe(), index).ifPresent(methods::add);
        }
        List<ItemStack> stock = CraftPlanning.poolOf(level, golem, workplace, target);
        return ProductionPlanner.plan(stock, methods, target, amount, depth, ProductionLimits.DEFAULT_WORK);
    }

    /**
     * The method of one recipe source, or empty if the source is not usable now: a machine recipe without a marked machine, or a recipe whose
     * ingredients no longer resolve.
     *
     * @param index the position of the source, which keeps the method's name unique
     */
    static Optional<Method> methodOf(ServerLevel level, Optional<Workshop> workshop, WorkshopRecipe recipe, int index) {
        boolean machine = recipe instanceof MachineRecipe;
        if (machine && (workshop.isEmpty() || MachineBatches.markedFor(level, workshop.get(), (MachineRecipe) recipe).isEmpty())) {
            return Optional.empty();
        }

        Optional<List<WorkshopRecipe.Cell>> ingredients = recipe.ingredientCells(level);
        if (ingredients.isEmpty()) {
            return Optional.empty();
        }

        List<Cell> cells = new ArrayList<>();
        for (WorkshopRecipe.Cell ingredient : ingredients.get()) {
            cells.add(new Cell(ingredient.wanted(), List.of(ingredient.example()), ingredient.perCraft(),
                    machine ? null : WorkshopProductions::remainderOf));
        }

        String name = BuiltInRegistries.ITEM.getKey(recipe.result().getItem()) + "#" + index;
        return Optional.of(new Method(name, machine, cells, List.of(recipe.result())));
    }

    /**
     * What one item taken from a crafting cell leaves behind: the crafting remainder of its item, as the item defines it. A recipe that leaves a
     * remainder only for some of its ingredients is approximated by this per-item rule.
     */
    static ItemStack remainderOf(ItemStack taken) {
        ItemStackTemplate remainder = taken.getItem().getCraftingRemainder();
        return remainder == null ? ItemStack.EMPTY : remainder.create();
    }
}
