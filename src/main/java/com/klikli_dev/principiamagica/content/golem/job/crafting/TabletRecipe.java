// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * What a Recipe Tablet holds: the 3x3 pattern of the recipe, the key of the recipe the server resolved from it, and the result of that recipe.
 * The pattern's stacks have a count of one, or are empty. The key and the result are only set by the server, see {@link TabletRecipes}.
 *
 * @param pattern the nine cells of the 3x3 grid, row by row
 * @param recipe  the key of the crafting recipe the pattern makes, empty while the tablet is blank or the pattern makes nothing
 * @param result  the item the recipe makes, empty while the tablet is blank
 */
public record TabletRecipe(List<ItemStack> pattern, Optional<ResourceKey<Recipe<?>>> recipe, ItemStack result) implements WorkshopRecipe {

    public static final int SIZE = 9;

    public static final TabletRecipe EMPTY = new TabletRecipe(emptyPattern(), Optional.empty(), ItemStack.EMPTY);

    private static final Codec<List<ItemStack>> PATTERN_CODEC = ItemStack.OPTIONAL_CODEC.listOf().comapFlatMap(
            stacks -> stacks.size() == SIZE ? DataResult.success(stacks) : DataResult.error(() -> "A recipe tablet holds " + SIZE + " cells"),
            stacks -> stacks);

    public static final Codec<TabletRecipe> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            PATTERN_CODEC.optionalFieldOf("pattern", emptyPattern()).forGetter(TabletRecipe::pattern),
            ResourceKey.codec(Registries.RECIPE).optionalFieldOf("recipe").forGetter(TabletRecipe::recipe),
            ItemStack.OPTIONAL_CODEC.optionalFieldOf("result", ItemStack.EMPTY).forGetter(TabletRecipe::result)
    ).apply(instance, TabletRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, TabletRecipe> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC.apply(ByteBufCodecs.list(SIZE)), TabletRecipe::pattern,
            ByteBufCodecs.optional(ResourceKey.streamCodec(Registries.RECIPE)), TabletRecipe::recipe,
            ItemStack.OPTIONAL_STREAM_CODEC, TabletRecipe::result,
            TabletRecipe::new
    );

    public TabletRecipe {
        List<ItemStack> cells = new ArrayList<>(SIZE);
        for (int index = 0; index < SIZE; index++) {
            ItemStack cell = index < pattern.size() ? pattern.get(index) : ItemStack.EMPTY;
            cells.add(cell.isEmpty() ? ItemStack.EMPTY : cell.copyWithCount(1));
        }
        pattern = List.copyOf(cells);
        recipe = recipe == null ? Optional.empty() : recipe;
        result = result == null || result.isEmpty() ? ItemStack.EMPTY : result.copy();
    }

    /**
     * Stacks compare by their item and components, see {@link ItemStack#matches}: {@link ItemStack} itself keeps identity equality, so a record of
     * stacks needs this to compare as values, for component equality and for tests.
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof TabletRecipe that
                && ItemStack.listMatches(this.pattern, that.pattern)
                && this.recipe.equals(that.recipe)
                && ItemStack.matches(this.result, that.result);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.pattern.stream().map(ItemStack::getItem).toList(), this.recipe, this.result.getItem());
    }

    private static List<ItemStack> emptyPattern() {
        List<ItemStack> cells = new ArrayList<>(SIZE);
        for (int index = 0; index < SIZE; index++) {
            cells.add(ItemStack.EMPTY);
        }
        return List.copyOf(cells);
    }

    /**
     * @return a copy of this tablet with the cell at the index set to one item of the stack, or emptied if the stack is empty
     */
    public TabletRecipe withCell(int index, ItemStack stack) {
        List<ItemStack> cells = new ArrayList<>(this.pattern);
        cells.set(index, stack.isEmpty() ? ItemStack.EMPTY : stack.copyWithCount(1));
        return new TabletRecipe(cells, Optional.empty(), ItemStack.EMPTY);
    }

    /**
     * @return a tablet with a blank pattern that makes the result, the form a PRINCIPIA-4 run is read into
     */
    public static TabletRecipe withResult(ItemStack result) {
        return new TabletRecipe(emptyPattern(), Optional.empty(), result);
    }

    /**
     * @return true if no cell of the pattern holds an item
     */
    public boolean isBlankPattern() {
        return this.pattern.stream().allMatch(ItemStack::isEmpty);
    }

    /**
     * @return true if the pattern holds no item, see {@link #isBlankPattern}
     */
    @Override
    public boolean isBlank() {
        return this.isBlankPattern();
    }

    /**
     * @return the number of cells that hold an item
     */
    public int filledCells() {
        return (int) this.pattern.stream().filter(stack -> !stack.isEmpty()).count();
    }

    /**
     * @return the cell at index, as a stack of one, or empty
     */
    public ItemStack cell(int index) {
        return this.pattern.get(index);
    }

    /**
     * The filled cells of the pattern, in cell order, with the items each may take from storage, see {@link TabletRecipes#cellPredicates}. Each cell
     * takes one item per craft. Empty if the recipe the tablet names no longer resolves, see {@link TabletRecipes#stillResolves}.
     */
    @Override
    public Optional<List<Cell>> ingredientCells(ServerLevel level) {
        return TabletRecipes.stillResolves(level, this).map(resolved -> {
            List<Cell> cells = new ArrayList<>();
            List<Optional<Predicate<ItemStack>>> predicates = TabletRecipes.cellPredicates(resolved.recipe(), this.pattern);
            for (int index = 0; index < predicates.size(); index++) {
                Optional<Predicate<ItemStack>> wanted = predicates.get(index);
                if (wanted.isPresent()) {
                    cells.add(new Cell(wanted.get(), CraftPlanning.exampleOf(this, index), 1));
                }
            }
            return List.copyOf(cells);
        });
    }

    /**
     * A crafting recipe is run by the crafting golems from their pouch, see {@link CraftPlanning}.
     */
    @Override
    public boolean golemRuns() {
        return true;
    }
}
