// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageRank;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * The rules of the crafting job that do not depend on the golem's behaviour: what a stock target asks for, how much of a container may leave it,
 * which ingredients the pouch holds for a craft, and what one craft does. The behaviours in this package only decide when to call these.
 * <p>
 * Stock: a sorted container keeps an item in stock when its Clay Seal's Items entry has an amount, see {@link SealConfig#stockFor}. The stock of
 * an item for a container is the items the container holds plus the claims of the other golems of its shared storage. Ingredients may leave a
 * container only down to the stock of their own item in it, so a stocked item never feeds another craft below its target.
 * <p>
 * Chunks: every container is read only if its chunk is loaded.
 */
public final class CraftPlanning {

    /**
     * The most crafts a golem plans in one batch, so its pouch can hold the batch's ingredients and results.
     */
    public static final int BATCH_MAX = 8;

    /**
     * Ticks one craft takes at full work speed. The sitting animation loops every 2.6 seconds, so a craft lasts one loop.
     */
    public static final int CRAFT_TICKS = 52;

    /**
     * Ticks a behaviour waits after it found nothing to do, before it scans again.
     */
    public static final int COOLDOWN_TICKS = 100;

    /**
     * The return tier of a container that has no room for a leftover, see {@link #returnTier}.
     */
    public static final int NO_TIER = Integer.MAX_VALUE;

    /**
     * A sorted container that needs crafts of the result, and how many crafts it needs.
     *
     * @param container the container
     * @param crafts    the crafts needed to reach the stock target, within the batch maximum
     */
    public record Goal(StorageContainer container, int crafts) {
    }

    /**
     * What a pouch can do for a batch.
     *
     * @param achievable how many crafts the pouch holds the ingredients for
     * @param missing    the ingredient that stops the next craft, empty if the whole batch is achievable
     */
    public record Shortfall(int achievable, Optional<Ingredient> missing) {
    }

    /**
     * The items picked for one craft.
     *
     * @param picked      one item per cell, empty for empty cells
     * @param missingCell the first cell no item could be picked for, or -1 if every cell is filled
     */
    public record Picks(List<ItemStack> picked, int missingCell) {
    }

    /**
     * The result of one craft.
     */
    public enum Outcome {
        /**
         * The craft happened: the ingredients are gone, the result and the remainders are in the pouch.
         */
        CRAFTED,
        /**
         * The pouch does not hold the ingredients for the craft.
         */
        MISSING,
        /**
         * The pouch has no room for the result and the remainders.
         */
        NO_ROOM,
        /**
         * The tablet's recipe no longer exists, or no longer makes the tablet's result from the picked items.
         */
        RECIPE_GONE
    }

    private CraftPlanning() {
    }

    /**
     * @return every usable container of the workplace's storage links, of the intake, sorted and catch-all ranks, in link order
     */
    public static List<StorageContainer> linked(ServerLevel level, Workplace workplace) {
        List<StorageContainer> containers = new ArrayList<>();
        for (StorageRank rank : List.of(StorageRank.INTAKE, StorageRank.SORTED, StorageRank.CATCH_ALL)) {
            containers.addAll(StorageItems.containers(level, workplace, rank));
        }
        return containers;
    }

    /**
     * @return the items of the kind in the handler, see {@link StorageItems#sameKind}
     */
    public static int countKind(ResourceHandler<ItemResource> handler, ItemStack kind) {
        int count = 0;
        for (int slot = 0; slot < handler.size(); slot++) {
            ItemResource resource = handler.getResource(slot);
            if (!resource.isEmpty() && StorageItems.sameKind(resource.toStack(), kind)) {
                count += handler.getAmountAsInt(slot);
            }
        }
        return count;
    }

    /**
     * @return the stock target of the kind in the container: the largest amount an Items entry of its seals keeps for the kind. Zero for any
     * container that is not sorted, and for kinds no entry keeps in stock.
     */
    public static int targetOf(Level level, StorageContainer container, ItemStack kind) {
        if (container.rank() != StorageRank.SORTED) {
            return 0;
        }

        int target = 0;
        for (SealConfig filter : container.filters()) {
            target = Math.max(target, filter.stockFor(kind, level));
        }
        return target;
    }

    /**
     * @return how many of the kind may leave the container: its count minus the stock target of the kind, never below zero
     */
    public static int takeable(Level level, StorageContainer container, ItemStack kind) {
        return Math.max(0, countKind(container.handler(), kind) - targetOf(level, container, kind));
    }

    /**
     * @return how many of the kind the other golems of the golem's shared storage claim for the container. Zero for a golem that is not shared.
     */
    public static int claimedByOthers(ServerLevel level, GolemEntity golem, BlockPos container, ItemStack kind) {
        Optional<UUID> storage = golem.sharedStorage();
        if (storage.isEmpty()) {
            return 0;
        }

        int total = 0;
        for (Map.Entry<UUID, CraftClaim> entry : SharedStorages.of(level).claims(storage.get()).entrySet()) {
            CraftClaim claim = entry.getValue();
            if (!entry.getKey().equals(golem.getUUID()) && claim.container().equals(container) && StorageItems.sameKind(claim.result(), kind)) {
                total += claim.remaining();
            }
        }
        return total;
    }

    /**
     * The sorted container of the workplace that needs the most urgent crafts of the result: the nearest one whose stock is short, counting the
     * claims of the other golems. Only containers the golem can reach (not reserved by another golem) are considered.
     *
     * @return the goal, or empty if no container needs a craft of the result
     */
    public static Optional<Goal> findGoal(ServerLevel level, GolemEntity golem, Workplace workplace, ItemStack result) {
        int perCraft = Math.max(1, result.getCount());
        return StorageItems.containers(level, workplace, StorageRank.SORTED).stream()
                .filter(container -> targetOf(level, container, result) > 0)
                .map(container -> {
                    int deficit = targetOf(level, container, result)
                            - countKind(container.handler(), result)
                            - claimedByOthers(level, golem, container.key(), result);
                    int crafts = deficit <= 0 ? 0 : (deficit + perCraft - 1) / perCraft;
                    return new Goal(container, Math.min(BATCH_MAX, crafts));
                })
                .filter(goal -> goal.crafts() > 0)
                .min(Comparator.comparingDouble(goal -> goal.container().pos().distSqr(golem.blockPosition())));
    }

    /**
     * @return true if some sorted container of the workplace keeps the item in stock at all, whether it is full or not
     */
    public static boolean anyStockTarget(ServerLevel level, Workplace workplace, ItemStack result) {
        return StorageItems.containers(level, workplace, StorageRank.SORTED).stream()
                .anyMatch(container -> targetOf(level, container, result) > 0);
    }

    /**
     * Picks one item per cell from the pool, cell by cell: each cell takes the first stack of the pool its ingredient accepts. The pool's stacks
     * are changed; pass copies.
     */
    public static Picks pick(List<ItemStack> pool, List<Optional<Ingredient>> cells) {
        List<ItemStack> picked = new ArrayList<>(cells.size());
        for (int cell = 0; cell < cells.size(); cell++) {
            Optional<Ingredient> ingredient = cells.get(cell);
            if (ingredient.isEmpty()) {
                picked.add(ItemStack.EMPTY);
                continue;
            }

            int slot = findAccepting(pool, ingredient.get());
            if (slot < 0) {
                return new Picks(picked, cell);
            }

            ItemStack stack = pool.get(slot);
            picked.add(stack.copyWithCount(1));
            stack.shrink(1);
        }
        return new Picks(picked, -1);
    }

    private static int findAccepting(List<ItemStack> pool, Ingredient ingredient) {
        for (int index = 0; index < pool.size(); index++) {
            ItemStack stack = pool.get(index);
            if (!stack.isEmpty() && ingredient.test(stack)) {
                return index;
            }
        }
        return -1;
    }

    /**
     * How many crafts of the batch the pouch holds the ingredients for, and what stops the next one. Simulates on a copy of the pouch.
     */
    public static Shortfall shortfall(CraftPouch pouch, List<Optional<Ingredient>> cells, int crafts) {
        List<ItemStack> pool = pouch.stacks();
        for (int craft = 0; craft < crafts; craft++) {
            Picks picks = pick(pool, cells);
            if (picks.missingCell() >= 0) {
                return new Shortfall(craft, cells.get(picks.missingCell()));
            }
        }
        return new Shortfall(crafts, Optional.empty());
    }

    /**
     * Moves up to the amount of the missing ingredient from the container into the pouch. Only what the stock floor of the container allows
     * leaves it, and only what fits into the pouch.
     *
     * @return how many items moved
     */
    public static int gatherFrom(ServerLevel level, StorageContainer container, Ingredient missing, int amount, CraftPouch pouch) {
        int moved = 0;
        ResourceHandler<ItemResource> handler = container.handler();
        for (int slot = 0; slot < handler.size() && moved < amount; slot++) {
            ItemResource resource = handler.getResource(slot);
            if (resource.isEmpty()) {
                continue;
            }

            ItemStack stack = resource.toStack();
            if (!missing.test(stack)) {
                continue;
            }

            int take = Math.min(amount - moved, Math.min(takeable(level, container, stack), pouch.room(stack)));
            take = Math.min(take, handler.getAmountAsInt(slot));
            if (take <= 0) {
                continue;
            }

            try (Transaction transaction = Transaction.openRoot()) {
                int extracted = handler.extract(slot, resource, take, transaction);
                if (extracted > 0) {
                    pouch.insert(stack.copyWithCount(extracted));
                    transaction.commit();
                    moved += extracted;
                }
            }
        }
        return moved;
    }

    /**
     * Crafts once from the pouch. The picked items are checked against the tablet's recipe, and the assembled result must be the run's result.
     * The ingredients leave the pouch, the result and the remainders of the recipe go into it. Nothing changes unless the craft happens.
     *
     * @return the outcome
     */
    public static Outcome craftOnce(ServerLevel level, GolemEntity golem, CraftRun run) {
        TabletRecipe tablet = RecipeTabletItem.recipeOf(golem.getTablet());
        Optional<TabletRecipes.Resolved> resolved = TabletRecipes.stillResolves(level, tablet);
        if (resolved.isEmpty()) {
            return Outcome.RECIPE_GONE;
        }

        CraftingRecipe recipe = resolved.get().recipe();
        List<Optional<Ingredient>> cells = TabletRecipes.cellIngredients(recipe, tablet.pattern());
        CraftPouch pouch = golem.getPouch();
        Picks picks = pick(pouch.stacks(), cells);
        if (picks.missingCell() >= 0) {
            return Outcome.MISSING;
        }

        CraftingInput input = CraftingInput.of(3, 3, picks.picked());
        if (!recipe.matches(input, level)) {
            return Outcome.RECIPE_GONE;
        }

        ItemStack result = recipe.assemble(input);
        if (result.isEmpty() || !ItemStack.isSameItemSameComponents(result, run.result()) || result.getCount() != run.result().getCount()) {
            return Outcome.RECIPE_GONE;
        }

        // The room is checked on a trial pouch: the ingredients leave first, then the result and the remainders must fit.
        CraftPouch trial = pouch.copy();
        for (ItemStack stack : picks.picked()) {
            if (!stack.isEmpty()) {
                trial.removeKind(stack, 1);
            }
        }
        List<ItemStack> remainders = recipe.getRemainingItems(input);
        List<ItemStack> outputs = new ArrayList<>();
        outputs.add(result);
        remainders.stream().filter(stack -> !stack.isEmpty()).forEach(outputs::add);
        for (ItemStack output : outputs) {
            if (trial.room(output) < output.getCount()) {
                return Outcome.NO_ROOM;
            }
            trial.insert(output);
        }

        for (ItemStack stack : picks.picked()) {
            if (!stack.isEmpty()) {
                pouch.removeKind(stack, 1);
            }
        }
        for (ItemStack output : outputs) {
            pouch.insert(output);
        }
        return Outcome.CRAFTED;
    }

    /**
     * Puts the pouch's results of the run into the stock container. Only the room of the container limits it.
     *
     * @return how many results went into the container
     */
    public static int deliverInto(ServerLevel level, StorageContainer container, CraftPouch pouch, ItemStack result) {
        int moved = 0;
        for (int slot = 0; slot < CraftPouch.SIZE; slot++) {
            ItemStack stack = pouch.get(slot);
            if (stack.isEmpty() || !ItemStack.isSameItemSameComponents(stack, result) || !StorageItems.accepts(level, container, stack)) {
                continue;
            }

            ItemStack kind = stack.copy();
            try (Transaction transaction = Transaction.openRoot()) {
                int inserted = container.handler().insert(ItemResource.of(kind), kind.getCount(), transaction);
                if (inserted > 0) {
                    transaction.commit();
                    pouch.removeKind(kind, inserted);
                    moved += inserted;
                }
            }
        }
        return moved;
    }

    /**
     * @return how many of the stack the container would take right now, the insert is simulated and nothing moves
     */
    public static int simulateInto(ServerLevel level, StorageContainer container, ItemStack stack) {
        return StorageItems.simulateInsert(container.handler(), stack, stack.getCount());
    }

    /**
     * The tier of a container for a leftover stack, lower is better: 0 for a sorted container that admits the stack, 1 for a catch-all, 2 for
     * the intake, 3 for any other container with room, the last resort. {@link #NO_TIER} if the container has no room for the stack.
     */
    public static int returnTier(ServerLevel level, StorageContainer container, ItemStack stack) {
        if (simulateInto(level, container, stack) <= 0) {
            return NO_TIER;
        }

        return switch (container.rank()) {
            case SORTED -> StorageItems.accepts(level, container, stack) ? 0 : 3;
            case CATCH_ALL -> 1;
            case INTAKE -> 2;
            default -> 3;
        };
    }

    /**
     * @return the best tier any of the containers offers for the stack, see {@link #returnTier}
     */
    public static int bestReturnTier(ServerLevel level, List<StorageContainer> containers, ItemStack stack) {
        int best = NO_TIER;
        for (StorageContainer container : containers) {
            best = Math.min(best, returnTier(level, container, stack));
        }
        return best;
    }

    /**
     * The best tier a container offers for the pouch's leftovers: the tier of the stacks that the container is the best home for. Empty stacks
     * and stacks no container has room for do not count.
     *
     * @return the tier, or {@link #NO_TIER} if the container is the best home for none of the leftovers
     */
    public static int offeredTier(ServerLevel level, List<StorageContainer> containers, StorageContainer container, CraftPouch pouch) {
        int offered = NO_TIER;
        for (ItemStack stack : pouch.stacks()) {
            if (stack.isEmpty()) {
                continue;
            }

            int best = bestReturnTier(level, containers, stack);
            if (best != NO_TIER && returnTier(level, container, stack) == best) {
                offered = Math.min(offered, best);
            }
        }
        return offered;
    }

    /**
     * Puts the pouch's stacks that the wanted predicate picks into the container, as far as it has room. Nothing else moves.
     *
     * @return how many items went into the container
     */
    public static int returnInto(StorageContainer container, CraftPouch pouch, Predicate<ItemStack> wanted) {
        int moved = 0;
        for (int slot = 0; slot < CraftPouch.SIZE; slot++) {
            ItemStack stack = pouch.get(slot);
            if (stack.isEmpty() || !wanted.test(stack)) {
                continue;
            }

            ItemStack kind = stack.copy();
            try (Transaction transaction = Transaction.openRoot()) {
                int inserted = container.handler().insert(ItemResource.of(kind), kind.getCount(), transaction);
                if (inserted > 0) {
                    transaction.commit();
                    pouch.removeKind(kind, inserted);
                    moved += inserted;
                }
            }
        }
        return moved;
    }

    /**
     * What a run does with its stock container, see {@link #classify}.
     */
    public enum TargetState {
        /**
         * The sorted container is there, in a loaded chunk: the run goes on.
         */
        PRESENT,
        /**
         * The container's chunk is not loaded: the run pauses, keeping its pouch and its claim, and resumes once the chunk loads.
         */
        PAUSED,
        /**
         * The container is not linked any more, it is broken, or it is no longer sorted: the run ends.
         */
        GONE
    }

    /**
     * Decides what a run does with its stock container. Not linked is gone. Linked in an unloaded chunk is paused, because the container may still
     * be there. Linked and loaded without a sorted container is gone: it was broken, or it is no longer sorted.
     */
    public static TargetState classify(boolean linked, boolean loaded, boolean sortedPresent) {
        if (!linked) {
            return TargetState.GONE;
        }

        if (!loaded) {
            return TargetState.PAUSED;
        }

        return sortedPresent ? TargetState.PRESENT : TargetState.GONE;
    }

    /**
     * @return the state of the run's stock container, see {@link #classify}. The link is found even if its chunk is unloaded, unlike the containers.
     */
    public static TargetState stockState(ServerLevel level, GolemEntity golem, CraftPurpose purpose) {
        return golem.getWorkplace(level).map(workplace -> {
            Optional<ContainerLink> link = workplace.links().stream()
                    .filter(candidate -> StorageRank.ofRole(candidate.role()) == StorageRank.SORTED)
                    .filter(candidate -> candidate.pos().equals(purpose.container())
                            || level.isLoaded(candidate.pos()) && StorageItems.canonical(level, candidate.pos()).equals(purpose.container()))
                    .findFirst();
            boolean loaded = link.map(found -> level.isLoaded(found.pos())).orElse(false);
            boolean present = loaded && stockOf(level, golem, purpose).isPresent();
            return classify(link.isPresent(), loaded, present);
        }).orElse(TargetState.GONE);
    }

    /**
     * @return the container of the workplace that the run is for: the linked sorted container at the canonical position, or empty if it is gone
     */
    public static Optional<StorageContainer> stockOf(ServerLevel level, GolemEntity golem, CraftPurpose purpose) {
        return golem.getWorkplace(level).flatMap(workplace -> StorageItems.containers(level, workplace, StorageRank.SORTED).stream()
                .filter(container -> container.key().equals(purpose.container()))
                .findFirst());
    }

    /**
     * @return the ingredient of each cell of the tablet's resolved recipe, see {@link TabletRecipes#cellIngredients}, or empty if the tablet does not resolve
     */
    public static Optional<List<Optional<Ingredient>>> cellsOf(ServerLevel level, GolemEntity golem) {
        TabletRecipe tablet = RecipeTabletItem.recipeOf(golem.getTablet());
        return TabletRecipes.stillResolves(level, tablet).map(resolved -> TabletRecipes.cellIngredients(resolved.recipe(), tablet.pattern()));
    }

    /**
     * @return the tablet's recipe, resolved on the server, or empty if the tablet is blank or its recipe no longer exists
     */
    public static Optional<TabletRecipes.Resolved> resolveTablet(ServerLevel level, GolemEntity golem) {
        return TabletRecipes.stillResolves(level, RecipeTabletItem.recipeOf(golem.getTablet()));
    }
}
