// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.job.crafting.WorkshopRecipe;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Detects mutually dependent keep-in-stock targets (cycles within the workshop's known recipes),
 * e.g. iron ingots &lt;-&gt; iron blocks, directly or over several steps through intermediate items.
 * <p>
 * A one-way dependency (sticks and torches) is NOT a conflict.
 * Results are cached per workshop and recomputed only when targets or known recipes change, never per tick.
 */
public final class StockConflicts {

    /**
     * A directed recipe dependency: making {@code result} consumes {@code ingredients}.
     */
    public record RecipeEdge(ItemStack result, List<ItemStack> ingredients) {
    }

    private record CacheKey(List<StockTarget> targets, List<ItemStack> recipeResults, int recipeCount, Set<UUID> loadedGolems) {
        @Override
        public boolean equals(Object other) {
            if (!(other instanceof CacheKey that)) {
                return false;
            }
            if (this.recipeCount != that.recipeCount || !this.loadedGolems.equals(that.loadedGolems)
                    || !this.targets.equals(that.targets) || this.recipeResults.size() != that.recipeResults.size()) {
                return false;
            }
            for (int i = 0; i < this.recipeResults.size(); i++) {
                if (!ItemStack.isSameItemSameComponents(this.recipeResults.get(i), that.recipeResults.get(i))) {
                    return false;
                }
            }
            return true;
        }

        @Override
        public int hashCode() {
            return this.targets.hashCode() * 31 + this.recipeCount;
        }
    }

    private static final Map<UUID, Map.Entry<CacheKey, List<List<ItemStack>>>> CACHE = new HashMap<>();

    private StockConflicts() {
    }

    /**
     * @return the cached conflict groups for the workshop (each group holds 2+ stock targets in a cycle).
     * Recomputes only when targets or recipes change.
     */
    public static List<List<ItemStack>> of(ServerLevel level, Workshop workshop) {
        List<StockTarget> targets = workshop.stockTargets();
        if (targets.size() < 2) {
            CACHE.remove(workshop.id());
            return List.of();
        }

        List<WorkshopRecipe> recipes = knownRecipes(level, workshop);
        List<ItemStack> results = recipes.stream().map(r -> r.result().copyWithCount(1)).toList();
        Set<UUID> golems = new HashSet<>();
        for (var golem : OrderAccounting.loadedGolems(level, workshop)) {
            golems.add(golem.getUUID());
        }
        CacheKey key = new CacheKey(targets, results, recipes.size(), Set.copyOf(golems));
        Map.Entry<CacheKey, List<List<ItemStack>>> cached = CACHE.get(workshop.id());
        if (cached != null && cached.getKey().equals(key)) {
            return cached.getValue();
        }

        List<List<ItemStack>> computed = compute(level, targets, recipes);
        CACHE.put(workshop.id(), Map.entry(key, computed));
        return computed;
    }

    /**
     * @return true if the given item belongs to any conflict group in the list
     */
    public static boolean contains(List<List<ItemStack>> conflicts, ItemStack item) {
        for (List<ItemStack> group : conflicts) {
            for (ItemStack member : group) {
                if (ItemStack.isSameItemSameComponents(member, item)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Computes conflict groups directly from explicit recipe edges (useful for unit/gametests).
     *
     * @return groups of 2 or more stock targets that can reach each other via {@code edges}
     */
    public static List<List<ItemStack>> findConflicts(List<StockTarget> targets, List<RecipeEdge> edges) {
        if (targets.size() < 2 || edges.isEmpty()) {
            return List.of();
        }

        List<ItemStack> nodes = new ArrayList<>();
        for (StockTarget target : targets) {
            indexOfOrAdd(nodes, target.item());
        }
        for (RecipeEdge edge : edges) {
            indexOfOrAdd(nodes, edge.result());
            for (ItemStack ingredient : edge.ingredients()) {
                indexOfOrAdd(nodes, ingredient);
            }
        }

        Set<Integer> targetIndices = new HashSet<>();
        for (StockTarget target : targets) {
            targetIndices.add(indexOfOrAdd(nodes, target.item()));
        }

        List<Set<Integer>> adj = new ArrayList<>(nodes.size());
        for (int i = 0; i < nodes.size(); i++) {
            adj.add(new HashSet<>());
        }
        for (RecipeEdge edge : edges) {
            int from = indexOfOrAdd(nodes, edge.result());
            for (ItemStack ingredient : edge.ingredients()) {
                int to = indexOfOrAdd(nodes, ingredient);
                if (from != to) {
                    adj.get(from).add(to);
                }
            }
        }

        return tarjanConflicts(nodes, adj, targetIndices);
    }

    /**
     * Invalidates cached conflict results for one workshop.
     */
    public static void invalidate(UUID workshop) {
        CACHE.remove(workshop);
    }

    /**
     * Clears all cached conflict results (e.g. on datapack reload or server stop).
     */
    public static void invalidateAll() {
        CACHE.clear();
    }

    public static void onServerStopped(ServerStoppedEvent event) {
        invalidateAll();
    }

    private static List<WorkshopRecipe> knownRecipes(ServerLevel level, Workshop workshop) {
        List<WorkshopRecipe> recipes = new ArrayList<>();
        for (WorkshopRecipes.Source source : WorkshopRecipes.pool(level, workshop)) {
            recipes.add(source.recipe());
        }
        return recipes;
    }

    private static List<List<ItemStack>> compute(ServerLevel level, List<StockTarget> targets, List<WorkshopRecipe> recipes) {
        List<ItemStack> universe = new ArrayList<>();
        for (StockTarget target : targets) {
            indexOfOrAdd(universe, target.item());
        }
        for (WorkshopRecipe recipe : recipes) {
            indexOfOrAdd(universe, recipe.result());
        }

        List<RecipeEdge> edges = new ArrayList<>();
        for (WorkshopRecipe recipe : recipes) {
            ItemStack result = recipe.result().copyWithCount(1);
            List<ItemStack> matchedIngredients = new ArrayList<>();
            for (WorkshopRecipe.Cell cell : recipe.ingredientCells(level).orElse(List.of())) {
                for (ItemStack candidate : universe) {
                    if (cell.wanted().test(candidate)) {
                        matchedIngredients.add(candidate);
                    }
                }
            }
            if (!matchedIngredients.isEmpty()) {
                edges.add(new RecipeEdge(result, matchedIngredients));
            }
        }
        return findConflicts(targets, edges);
    }

    private static int indexOfOrAdd(List<ItemStack> nodes, ItemStack stack) {
        ItemStack single = stack.copyWithCount(1);
        for (int i = 0; i < nodes.size(); i++) {
            if (ItemStack.isSameItemSameComponents(nodes.get(i), single)) {
                return i;
            }
        }
        nodes.add(single);
        return nodes.size() - 1;
    }

    /**
     * Tarjan's strongly connected components algorithm. Any SCC containing 2 or more stock targets is reported as a conflict group.
     */
    private static List<List<ItemStack>> tarjanConflicts(List<ItemStack> nodes, List<Set<Integer>> adj, Set<Integer> targetIndices) {
        int n = nodes.size();
        int[] index = new int[n];
        int[] lowlink = new int[n];
        boolean[] onStack = new boolean[n];
        for (int i = 0; i < n; i++) {
            index[i] = -1;
        }
        Deque<Integer> stack = new ArrayDeque<>();
        List<List<ItemStack>> conflicts = new ArrayList<>();
        int[] nextIndex = {0};

        for (int v = 0; v < n; v++) {
            if (index[v] == -1) {
                strongConnect(v, nodes, adj, targetIndices, index, lowlink, onStack, stack, nextIndex, conflicts);
            }
        }
        return List.copyOf(conflicts);
    }

    private static void strongConnect(int v, List<ItemStack> nodes, List<Set<Integer>> adj, Set<Integer> targetIndices,
                                      int[] index, int[] lowlink, boolean[] onStack, Deque<Integer> stack,
                                      int[] nextIndex, List<List<ItemStack>> conflicts) {
        index[v] = nextIndex[0];
        lowlink[v] = nextIndex[0];
        nextIndex[0]++;
        stack.push(v);
        onStack[v] = true;

        for (int w : adj.get(v)) {
            if (index[w] == -1) {
                strongConnect(w, nodes, adj, targetIndices, index, lowlink, onStack, stack, nextIndex, conflicts);
                lowlink[v] = Math.min(lowlink[v], lowlink[w]);
            } else if (onStack[w]) {
                lowlink[v] = Math.min(lowlink[v], index[w]);
            }
        }

        if (lowlink[v] == index[v]) {
            List<ItemStack> targetGroup = new ArrayList<>();
            int w;
            do {
                w = stack.pop();
                onStack[w] = false;
                if (targetIndices.contains(w)) {
                    targetGroup.add(nodes.get(w));
                }
            } while (w != v);
            if (targetGroup.size() >= 2) {
                conflicts.add(List.copyOf(targetGroup));
            }
        }
    }
}
