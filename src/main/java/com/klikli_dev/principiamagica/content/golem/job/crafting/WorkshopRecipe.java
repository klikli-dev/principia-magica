// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * What a Recipe Tablet makes for the workshop, in one of its two forms: a crafting recipe, which the golem crafts itself from its pouch (see
 * {@link TabletRecipe}), or a machine recipe, which the golem feeds into a machine and collects from it later (see {@link MachineRecipe}).
 * <p>
 * The workshop treats both alike through this interface: a recipe makes a result, a tablet may be blank, and a recipe names the items one craft takes.
 * The forms differ in two things only, and both sit behind this interface: how the golems plan the ingredients they gather, see
 * {@link #ingredientCells}, and whether a golem may start a run for the recipe, see {@link #golemRuns}.
 */
public sealed interface WorkshopRecipe permits TabletRecipe, MachineRecipe {

    /**
     * @return what one craft makes: the crafting result, or the output one run of the machine gives
     */
    ItemStack result();

    /**
     * @return true if the recipe holds nothing yet: a tablet that was never written
     */
    boolean isBlank();

    /**
     * One ingredient cell of a craft: the items it takes, one example of them for the players, and how many of them one craft takes.
     *
     * @param wanted   the items the cell takes
     * @param example  one example item of the cell, a stack of one
     * @param perCraft how many items one craft takes from the cell, at least one
     */
    record Cell(Predicate<ItemStack> wanted, ItemStack example, int perCraft) {
    }

    /**
     * @return the cells one craft takes, in order, or empty if the recipe is not usable now: a crafting recipe whose recipe is gone, or a machine
     * recipe that is not valid, see {@link MachineRecipes#problem}
     */
    Optional<List<Cell>> ingredientCells(ServerLevel level);

    /**
     * @return true if a golem may start a run for the recipe now. A recipe that is not run by golems still counts for the orders, the previews and
     * the craftables, and only the choice of runs skips it, see {@link RunChooser}.
     */
    boolean golemRuns();
}
