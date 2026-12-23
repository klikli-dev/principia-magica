// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Resolves the pattern of a Recipe Tablet to a crafting recipe on the server, and the ingredients a golem needs for it. The client never decides
 * a recipe: it only sends grid edits, see {@link TabletRecipe}.
 * <p>
 * The ingredients of a cell are the ones of the recipe that accept the cell's item, so a tag alternative works: a tablet with an oak plank in a
 * planks cell takes any planks. A special recipe without fixed ingredients uses the exact item of the cell.
 */
public final class TabletRecipes {

    private TabletRecipes() {
    }

    /**
     * A recipe the pattern makes.
     *
     * @param key    the key of the recipe, as the tablet stores it
     * @param recipe the recipe
     * @param result what the recipe makes from the pattern
     */
    public record Resolved(ResourceKey<Recipe<?>> key, CraftingRecipe recipe, ItemStack result) {
    }

    /**
     * @return the tablet with its recipe and result resolved from its pattern: empty recipe and result if the pattern makes nothing
     */
    public static TabletRecipe resolve(ServerLevel level, TabletRecipe tablet) {
        Optional<Resolved> resolved = resolvePattern(level, tablet.pattern());
        return resolved
                .map(found -> new TabletRecipe(tablet.pattern(), Optional.of(found.key()), found.result()))
                .orElse(new TabletRecipe(tablet.pattern(), Optional.empty(), ItemStack.EMPTY));
    }

    /**
     * @return the recipe the pattern makes, and what it makes, or empty if the pattern is blank or makes nothing
     */
    public static Optional<Resolved> resolvePattern(ServerLevel level, List<ItemStack> pattern) {
        if (pattern.stream().allMatch(ItemStack::isEmpty)) {
            return Optional.empty();
        }

        CraftingInput input = CraftingInput.of(3, 3, pattern);
        return level.recipeAccess().getRecipeFor(RecipeType.CRAFTING, input, level).flatMap(holder -> {
            ItemStack result = holder.value().assemble(input);
            return result.isEmpty() ? Optional.empty() : Optional.of(new Resolved(holder.id(), holder.value(), result));
        });
    }

    /**
     * @return the recipe a tablet names, if it still exists and still makes the tablet's pattern into its result. Empty if the recipe is gone.
     */
    public static Optional<Resolved> stillResolves(ServerLevel level, TabletRecipe tablet) {
        if (tablet.recipe().isEmpty()) {
            return Optional.empty();
        }

        Optional<RecipeHolder<?>> holder = level.recipeAccess().byKey(tablet.recipe().get());
        if (holder.isEmpty() || !(holder.get().value() instanceof CraftingRecipe recipe)) {
            return Optional.empty();
        }

        CraftingInput input = CraftingInput.of(3, 3, tablet.pattern());
        if (!recipe.matches(input, level)) {
            return Optional.empty();
        }

        ItemStack result = recipe.assemble(input);
        return result.isEmpty() ? Optional.empty() : Optional.of(new Resolved(tablet.recipe().get(), recipe, result));
    }

    /**
     * The items each filled cell of the pattern may take from storage. A recipe with fixed ingredients accepts any item that an ingredient accepting
     * the cell's item accepts, so a planks cell takes any planks. A special recipe accepts the cell's item with its components. Several cells may
     * accept the same item; the recipe check on the picks decides the assignment, see {@link CraftPlanner#pick}.
     *
     * @return one predicate per cell, empty for an empty cell
     */
    public static List<Optional<Predicate<ItemStack>>> cellPredicates(CraftingRecipe recipe, List<ItemStack> pattern) {
        List<Ingredient> fixed = recipe.isSpecial() ? List.of() : recipe.placementInfo().ingredients();
        List<Optional<Predicate<ItemStack>>> cells = new ArrayList<>(pattern.size());
        for (ItemStack cell : pattern) {
            if (cell.isEmpty()) {
                cells.add(Optional.empty());
            } else if (recipe.isSpecial()) {
                cells.add(Optional.of(stack -> ItemStack.isSameItemSameComponents(stack, cell)));
            } else {
                List<Ingredient> accepting = fixed.stream().filter(ingredient -> ingredient.test(cell)).toList();
                if (accepting.isEmpty()) {
                    cells.add(Optional.of(stack -> stack.is(cell.getItem())));
                } else {
                    cells.add(Optional.of(stack -> accepting.stream().anyMatch(ingredient -> ingredient.test(stack))));
                }
            }
        }
        return cells;
    }
}
