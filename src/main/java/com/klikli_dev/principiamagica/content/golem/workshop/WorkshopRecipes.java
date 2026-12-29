// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipes;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipes;
import com.klikli_dev.principiamagica.content.golem.job.crafting.WorkshopRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.shelf.TabletShelfBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.AddServerReloadListenersEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The recipes a workshop's golems craft from when they have no run open: the resolved written tablets of the workshop's loaded shelves first, in part
 * and slot order, then the resolved written tablets of its loaded member crafting golems, in member (join) order. Duplicate recipes count once.
 * Boardless golems use only their own tablet.
 * <p>
 * Resolving every tablet on each scan of each golem is wasted work, so both the shelf list and the combined workshop pool are cached per workshop.
 * They are dropped when a shelf changes, a part is linked or unlinked, the workshop's group or members change, a member golem's tablet changes, a
 * member golem loads, unloads, or changes dimension, when the datapack reloads, and when the server stops.
 */
public final class WorkshopRecipes {

    /**
     * The resolved tablets of a workshop, with the shelves that were loaded when they were resolved. A cache entry is stale once the loaded shelves
     * differ, so a shelf whose chunk loads or unloads is resolved again.
     */
    private record Cached(List<ShelfTablet> tablets, Set<BlockPos> loaded) {
    }

    private static final Map<UUID, Cached> CACHE = new HashMap<>();
    private static final Map<UUID, List<Source>> POOL_CACHE = new HashMap<>();

    private WorkshopRecipes() {
    }

    /**
     * A written tablet on a loaded shelf of a workshop, resolved to its recipe. A crafting recipe is resolved to its key and its result; a machine
     * recipe is as it is written.
     *
     * @param shelf  the position of the shelf
     * @param recipe the tablet's recipe
     */
    public record ShelfTablet(BlockPos shelf, WorkshopRecipe recipe) {
    }

    /**
     * What a golem with no open run crafts from, or what an order is planned from: a recipe in either form.
     *
     * @param recipe the recipe; a crafting recipe with its key and its result
     * @param shelf  the shelf the recipe is on, or empty if it is the golem's own tablet
     */
    public record Source(WorkshopRecipe recipe, Optional<BlockPos> shelf) {
    }

    /**
     * @return the resolved tablets on the loaded shelves of the workshop, in part and slot order. Cached until a change drops them.
     */
    public static List<ShelfTablet> shelfTablets(ServerLevel level, Workshop workshop) {
        Set<BlockPos> loaded = loadedShelves(level, workshop);
        Cached cached = CACHE.get(workshop.id());
        if (!cacheStillAnswers(cached == null ? null : cached.loaded(), loaded)) {
            cached = new Cached(resolve(level, workshop), loaded);
            CACHE.put(workshop.id(), cached);
            invalidatePool(workshop.id());
        }
        return cached.tablets();
    }

    /**
     * The shared recipe pool of a workshop: written tablets on its loaded linked shelves first (in part and slot order), then written tablets held
     * by its loaded member crafting golems (in member join order). Duplicate recipes count once, keeping the first occurrence (so a shelf tablet wins
     * over a golem tablet). Cached until a shelf, part, member, golem tablet, or golem load state changes.
     */
    public static List<Source> pool(ServerLevel level, Workshop workshop) {
        List<ShelfTablet> shelves = shelfTablets(level, workshop);
        List<Source> cached = POOL_CACHE.get(workshop.id());
        if (cached != null) {
            return cached;
        }

        List<Source> sources = new ArrayList<>();
        Set<WorkshopRecipe> seen = new HashSet<>();
        for (ShelfTablet shelf : shelves) {
            if (seen.add(shelf.recipe())) {
                sources.add(new Source(shelf.recipe(), Optional.of(shelf.shelf())));
            }
        }
        for (GolemEntity golem : OrderAccounting.craftingGolems(level, workshop)) {
            writtenOn(golem)
                    .flatMap(written -> resolvedOf(level, written))
                    .ifPresent(resolved -> {
                        if (seen.add(resolved)) {
                            sources.add(new Source(resolved, Optional.empty()));
                        }
                    });
        }
        List<Source> frozen = List.copyOf(sources);
        POOL_CACHE.put(workshop.id(), frozen);
        return frozen;
    }

    /**
     * The decision of the shelf cache: a cached list answers for a workshop while the shelves loaded now are the ones it was resolved with. A shelf
     * that loads or unloads makes the list stale, so the next use resolves the tablets again. Nothing cached never answers.
     *
     * @param resolvedWith the loaded shelves the list was resolved with, or null if nothing is cached
     * @param loaded       the loaded shelves now
     * @return true if the cached tablets still answer
     */
    public static boolean cacheStillAnswers(@Nullable Set<BlockPos> resolvedWith, Set<BlockPos> loaded) {
        return resolvedWith != null && resolvedWith.equals(loaded);
    }

    /**
     * @return the positions of the workshop's shelves whose chunks are loaded now
     */
    private static Set<BlockPos> loadedShelves(ServerLevel level, Workshop workshop) {
        Set<BlockPos> loaded = new HashSet<>();
        for (WorkshopPart part : workshop.parts()) {
            if (part.kind() == PartKind.SHELF && level.isLoaded(part.pos())) {
                loaded.add(part.pos().immutable());
            }
        }
        return Set.copyOf(loaded);
    }

    private static List<ShelfTablet> resolve(ServerLevel level, Workshop workshop) {
        List<ShelfTablet> found = new ArrayList<>();
        for (WorkshopPart part : workshop.parts()) {
            if (part.kind() != PartKind.SHELF || !level.isLoaded(part.pos())) {
                continue;
            }

            if (!(level.getBlockEntity(part.pos()) instanceof TabletShelfBlockEntity shelf)) {
                continue;
            }

            for (WorkshopRecipe recipe : shelf.written()) {
                resolvedOf(level, recipe).ifPresent(resolved -> found.add(new ShelfTablet(part.pos().immutable(), resolved)));
            }
        }
        return List.copyOf(found);
    }

    /**
     * @return the recipe as it is usable now: a crafting recipe with its key and its result, empty if its pattern does not resolve any more. A machine
     * recipe is usable as it is written, see {@link MachineRecipes#problem}.
     */
    static Optional<WorkshopRecipe> resolvedOf(ServerLevel level, WorkshopRecipe recipe) {
        if (recipe instanceof TabletRecipe tablet) {
            return TabletRecipes.stillResolves(level, tablet)
                    .map(resolved -> new TabletRecipe(tablet.pattern(), Optional.of(resolved.key()), resolved.result()));
        }
        return Optional.of(recipe);
    }

    /**
     * @return the first tablet a golem with no open run crafts from: for a golem on a board, the first source in its workshop's pool; for a boardless
     * golem, its own tablet if that still makes a result. Empty if none exists.
     */
    public static Optional<Source> sourceFor(ServerLevel level, GolemEntity golem) {
        return sourcesFor(level, golem).stream().findFirst();
    }

    /**
     * Every recipe a golem can craft from. On an order board, every crafting golem shares the workshop's {@link #pool(ServerLevel, Workshop)} (loaded
     * shelf tablets first, then loaded member crafting golems' tablets in join order, deduplicated). A boardless golem uses only its own tablet.
     * A run picks among the ones a golem runs, see {@link com.klikli_dev.principiamagica.content.golem.job.crafting.RunChooser}; orders, previews and
     * craftables all read this same pool.
     */
    public static List<Source> sourcesFor(ServerLevel level, GolemEntity golem) {
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isPresent()) {
            return pool(level, workshop.get());
        }

        Optional<WorkshopRecipe> own = writtenOn(golem).flatMap(written -> resolvedOf(level, written));
        return own.map(recipe -> List.of(new Source(recipe, Optional.empty()))).orElse(List.of());
    }

    /**
     * @return the recipe written on the golem's own tablet: a valid machine recipe, or a pattern, which may not resolve now, see {@link #resolvedOf}
     */
    static Optional<WorkshopRecipe> writtenOn(GolemEntity golem) {
        ItemStack tablet = golem.getTablet();
        Optional<MachineRecipe> machine = RecipeTabletItem.machineOf(tablet);
        if (machine.isPresent()) {
            return MachineRecipes.problem(machine.get()).isEmpty() ? Optional.of(machine.get()) : Optional.empty();
        }
        TabletRecipe own = RecipeTabletItem.recipeOf(tablet);
        return own.isBlankPattern() ? Optional.empty() : Optional.of(own);
    }

    /**
     * @return whether any written tablet (resolved or not) is on the golem itself, or for a board golem, on any loaded shelf or loaded crafting
     * member of its workshop. A blank tablet does not count: it tells "no recipe" from "recipe gone" for the status.
     */
    public static boolean hasAnyTablet(ServerLevel level, GolemEntity golem) {
        if (hasWrittenTablet(golem)) {
            return true;
        }

        return WorkshopBoards.boardWorkshopOf(level, golem)
                .map(workshop -> !shelfTablets(level, workshop).isEmpty()
                        || OrderAccounting.craftingGolems(level, workshop).stream().anyMatch(WorkshopRecipes::hasWrittenTablet))
                .orElse(false);
    }

    private static boolean hasWrittenTablet(GolemEntity golem) {
        ItemStack tablet = golem.getTablet();
        return RecipeTabletItem.machineOf(tablet).isPresent() || !RecipeTabletItem.recipeOf(tablet).isBlankPattern();
    }

    /**
     * Drops the cached pool of the workshop without dropping its shelf list: used when a member golem joins, leaves, loads, unloads, or changes its
     * tablet.
     */
    public static void invalidatePool(UUID workshop) {
        POOL_CACHE.remove(workshop);
        CraftableKeeper.changed(workshop);
        StockConflicts.invalidate(workshop);
        WorkshopProductions.tabletsChanged();
    }

    /**
     * Drops the shelf and pool caches of the workshop, so its shelves and pool are resolved again on the next use.
     */
    public static void invalidate(UUID workshop) {
        CACHE.remove(workshop);
        invalidatePool(workshop);
    }

    /**
     * Drops the cache of every workshop that has a part at the position: a shelf that changed or was broken. Those workshops are counted again, see
     * {@link CraftableKeeper}.
     */
    public static void invalidateShelf(ServerLevel level, BlockPos shelf) {
        for (Workshop workshop : Workshops.of(level).all()) {
            if (workshop.parts().stream().anyMatch(part -> part.pos().equals(shelf))) {
                invalidate(workshop.id());
            }
        }
    }

    /**
     * Drops every cache: the datapack reloaded, so the recipes may resolve differently, or the server stopped.
     */
    public static void invalidateAll() {
        CACHE.clear();
        POOL_CACHE.clear();
        WorkshopProductions.forgetAll();
        StockConflicts.invalidateAll();
    }

    /**
     * Invalidates a workshop's recipe pool when one of its member golems loads into a level or arrives from another dimension.
     */
    public static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof GolemEntity golem) {
            golem.workshop().ifPresent(id -> {
                invalidatePool(id);
                if (event.getLevel() instanceof ServerLevel level) {
                    Workshops.of(level).wake(id);
                }
            });
        }
    }

    /**
     * Invalidates a workshop's recipe pool when one of its member golems unloads, leaves, dies, is picked up, or changes dimension.
     */
    public static void onEntityLeaveLevel(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof GolemEntity golem) {
            golem.workshop().ifPresent(id -> {
                invalidatePool(id);
                if (event.getLevel() instanceof ServerLevel level) {
                    Workshops.of(level).wake(id);
                }
            });
        }
    }

    /**
     * Drops every cache when the datapack reloads. A reload resolves the tablets again, even if their recipes did not change.
     */
    public static void onAddServerReloadListeners(AddServerReloadListenersEvent event) {
        event.addListener(Identifier.fromNamespaceAndPath(PrincipiaMagica.MODID, "workshop_recipes"), new SimplePreparableReloadListener<Void>() {
            @Override
            protected Void prepare(ResourceManager resourceManager, ProfilerFiller profiler) {
                return null;
            }

            @Override
            protected void apply(Void prepared, ResourceManager resourceManager, ProfilerFiller profiler) {
                invalidateAll();
            }
        });
    }

    /**
     * Drops every cache when the server stops, so a later world with the same workshop ids starts clean.
     */
    public static void onServerStopped(ServerStoppedEvent event) {
        invalidateAll();
    }
}
