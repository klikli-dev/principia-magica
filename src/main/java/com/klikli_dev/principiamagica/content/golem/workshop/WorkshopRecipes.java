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
 * The recipes a workshop's golems craft from when they have no run open: the written tablets of the workshop's loaded shelves, resolved to their
 * recipes. A golem looks at its own tablet first, and then at these, in the order of the shelves' parts and the shelves' slots.
 * <p>
 * Resolving every shelf tablet on each scan of each golem is wasted work, so the resolved list is cached per workshop. It is dropped when a shelf
 * changes, when a part is linked or unlinked, when the workshop's group changes, when the datapack reloads, and when the server stops.
 */
public final class WorkshopRecipes {

    /**
     * The resolved tablets of a workshop, with the shelves that were loaded when they were resolved. A cache entry is stale once the loaded shelves
     * differ, so a shelf whose chunk loads or unloads is resolved again.
     */
    private record Cached(List<ShelfTablet> tablets, Set<BlockPos> loaded) {
    }

    private static final Map<UUID, Cached> CACHE = new HashMap<>();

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
        }
        return cached.tablets();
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
     * @return the tablet a golem with no open run crafts from: its own tablet if that still makes a result, else the first resolved tablet of the
     * loaded shelves of its workshop. Empty if neither exists.
     */
    public static Optional<Source> sourceFor(ServerLevel level, GolemEntity golem) {
        return sourcesFor(level, golem).stream().findFirst();
    }

    /**
     * Every recipe a golem can craft from: its own tablet first if that still makes a result, then every resolved tablet of the loaded shelves of its
     * workshop, in part and slot order, in either form. A run picks among the ones a golem runs, see
     * {@link com.klikli_dev.principiamagica.content.golem.job.crafting.RunChooser}; the orders, previews and craftables count them all.
     */
    public static List<Source> sourcesFor(ServerLevel level, GolemEntity golem) {
        List<Source> sources = new ArrayList<>();
        writtenOn(golem).flatMap(written -> resolvedOf(level, written)).ifPresent(own -> sources.add(new Source(own, Optional.empty())));

        WorkshopBoards.boardWorkshopOf(level, golem).ifPresent(workshop -> {
            for (ShelfTablet shelf : shelfTablets(level, workshop)) {
                sources.add(new Source(shelf.recipe(), Optional.of(shelf.shelf())));
            }
        });
        return List.copyOf(sources);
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
     * @return whether the golem's tablet holds a pattern or a machine recipe, or its workshop's shelves hold a written tablet. A blank tablet does not
     * count: it tells "no recipe" from "recipe gone" for the status.
     */
    public static boolean hasAnyTablet(ServerLevel level, GolemEntity golem) {
        ItemStack tablet = golem.getTablet();
        if (RecipeTabletItem.machineOf(tablet).isPresent() || !RecipeTabletItem.recipeOf(tablet).isBlankPattern()) {
            return true;
        }

        return WorkshopBoards.boardWorkshopOf(level, golem).map(workshop -> !shelfTablets(level, workshop).isEmpty()).orElse(false);
    }

    /**
     * Drops the cache of the workshop, so its shelves are resolved again on the next use.
     */
    public static void invalidate(UUID workshop) {
        CACHE.remove(workshop);
        CraftableKeeper.changed(workshop);
    }

    /**
     * Drops the cache of every workshop that has a part at the position: a shelf that changed or was broken. Those workshops are counted again, see
     * {@link CraftableKeeper}.
     */
    public static void invalidateShelf(ServerLevel level, BlockPos shelf) {
        for (Workshop workshop : Workshops.of(level).all()) {
            if (workshop.parts().stream().anyMatch(part -> part.pos().equals(shelf))) {
                CACHE.remove(workshop.id());
                CraftableKeeper.changed(workshop.id());
            }
        }
    }

    /**
     * Drops every cache: the datapack reloaded, so the recipes may resolve differently, or the server stopped.
     */
    public static void invalidateAll() {
        CACHE.clear();
        WorkshopProductions.forgetAll();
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
