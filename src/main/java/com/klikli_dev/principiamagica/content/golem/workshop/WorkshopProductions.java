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
import com.klikli_dev.principiamagica.content.golem.workshop.production.Step;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.DynamicOps;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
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
     * A golem's own tablet as written: what the union of the workshop is made of, see {@link #methodsOf(ServerLevel, Workshop)}.
     */
    private record GolemTablet(UUID golem, WorkshopRecipe recipe) {
    }

    /**
     * What the methods of a workshop depend on: the golems' tablets by golem, the shelves' tablets, and for each machine recipe among them whether a
     * machine is marked for it.
     */
    private record Inputs(List<GolemTablet> golems, List<WorkshopRecipes.ShelfTablet> shelves, List<Boolean> marked) {
    }

    /**
     * The methods of a workshop as last built, with the picks searched so far for the steps made with them.
     */
    private record Known(Inputs inputs, Map<String, Method> methods, Map<String, MachineRecipe> machines,
                         Map<Step, Optional<List<List<ItemStack>>>> picks) {
    }

    /**
     * When the inputs of a workshop were last looked at: the game tick, the workshop as it was, and the count of changed tablets.
     */
    private record Looked(long tick, Workshop workshop, int changes) {
    }

    private static final Map<UUID, Looked> LOOKED = new HashMap<>();

    /**
     * How often a golem's tablet or a shelf changed, see {@link #tabletsChanged}.
     */
    private static int changes;

    /**
     * A golem or a shelf holds other tablets than before: the recipes of the workshops are looked at anew.
     */
    public static void tabletsChanged() {
        changes++;
    }

    /**
     * The methods of each workshop. A working golem asks for them on every tick, so they are built anew only when their {@link Inputs} change.
     */
    private static final Map<UUID, Known> KNOWN = new HashMap<>();

    /**
     * Plans the amount of the target for a golem from what it crafts in one step, its own tablet and the workshop's shelves, with the default work
     * bound, see {@link ProductionLimits#DEFAULT_WORK}. The stock is the golem's pool.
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
     * The methods the workshop can plan a production with: the tablets of all its loaded crafting golems and of its loaded shelves. A recipe of the
     * same name is listed once. The order is the planner's priority: with the tablets of one golem at most, that golem's tablet and then the shelves,
     * as the golem crafts in one step; with tablets on several golems, the shelves first and then the golems by their ids.
     */
    public static List<Method> methodsOf(ServerLevel level, Workshop workshop) {
        return List.copyOf(known(level, workshop).methods().values());
    }

    /**
     * The method of the workshop with the name of a step, see {@link #methodsOf(ServerLevel, Workshop)}. Empty if no tablet of the workshop holds the
     * step's recipe now, so no golem can make the step.
     */
    public static Optional<Method> methodNamed(ServerLevel level, Workshop workshop, String name) {
        return Optional.ofNullable(known(level, workshop).methods().get(name));
    }

    /**
     * @return the machine recipe of the workshop's method with the name, empty if the workshop has no such machine method now
     */
    static Optional<MachineRecipe> machineNamed(ServerLevel level, Workshop workshop, String name) {
        return Optional.ofNullable(known(level, workshop).machines().get(name));
    }

    /**
     * @return the picks of every craft of the step, see {@link ProductionCrafts#crafts}, from the workshop's method of the step; empty if the workshop
     * has no such method now. The search is made once for each step and method.
     */
    static Optional<List<List<ItemStack>>> picksOf(ServerLevel level, Workshop workshop, Step step) {
        Known known = known(level, workshop);
        Method method = known.methods().get(step.recipe());
        return method == null ? Optional.empty() : known.picks().computeIfAbsent(step, found -> ProductionCrafts.crafts(method, step));
    }

    /**
     * Forgets the methods of all workshops: the recipes changed, or the server stopped.
     */
    static void forgetAll() {
        KNOWN.clear();
        LOOKED.clear();
    }

    private static Known known(ServerLevel level, Workshop workshop) {
        // The golems ask on every tick they work: what the methods depend on is gathered once in a tick
        Looked looked = new Looked(level.getGameTime(), workshop, changes);
        Looked last = LOOKED.get(workshop.id());
        if (last != null && last.tick() == looked.tick() && last.workshop() == looked.workshop() && last.changes() == looked.changes()) {
            return KNOWN.get(workshop.id());
        }
        LOOKED.put(workshop.id(), looked);
        TickCost.count(TickCost.Work.RECIPE_KEY, workshop.id());

        List<GolemTablet> golems = new ArrayList<>();
        for (GolemEntity golem : OrderAccounting.craftingGolems(level, workshop)) {
            WorkshopRecipes.writtenOn(golem).ifPresent(recipe -> golems.add(new GolemTablet(golem.getUUID(), recipe)));
        }
        golems.sort(Comparator.comparing(GolemTablet::golem));
        List<WorkshopRecipes.ShelfTablet> shelves = WorkshopRecipes.shelfTablets(level, workshop);
        List<Boolean> marked = new ArrayList<>();
        for (GolemTablet golem : golems) {
            addMarked(level, workshop, golem.recipe(), marked);
        }
        for (WorkshopRecipes.ShelfTablet shelf : shelves) {
            addMarked(level, workshop, shelf.recipe(), marked);
        }

        Inputs inputs = new Inputs(golems, shelves, marked);
        Known known = KNOWN.get(workshop.id());
        if (known != null && known.inputs().equals(inputs)) {
            return known;
        }

        List<WorkshopRecipes.Source> sources = sourcesOf(level, inputs);
        Map<String, Method> methods = new LinkedHashMap<>();
        for (Method method : methodsFrom(level, Optional.of(workshop), sources, false)) {
            methods.putIfAbsent(method.id(), method);
        }
        Map<String, MachineRecipe> machines = new HashMap<>();
        for (WorkshopRecipes.Source source : sources) {
            if (source.recipe() instanceof MachineRecipe machine) {
                machines.putIfAbsent(nameOf(level, source), machine);
            }
        }
        // A machine without a marked machine is no method, so its recipe is not listed either
        machines.keySet().retainAll(methods.keySet());
        known = new Known(inputs, methods, machines, new HashMap<>());
        KNOWN.put(workshop.id(), known);
        return known;
    }

    /**
     * @return the recipes of the tablets, in the order of the planner's priority, see {@link #methodsOf(ServerLevel, Workshop)}
     */
    private static List<WorkshopRecipes.Source> sourcesOf(ServerLevel level, Inputs inputs) {
        List<WorkshopRecipes.Source> own = new ArrayList<>();
        for (GolemTablet golem : inputs.golems()) {
            WorkshopRecipes.resolvedOf(level, golem.recipe()).ifPresent(recipe -> own.add(new WorkshopRecipes.Source(recipe, Optional.empty())));
        }
        List<WorkshopRecipes.Source> sources = new ArrayList<>();
        for (WorkshopRecipes.ShelfTablet shelf : inputs.shelves()) {
            sources.add(new WorkshopRecipes.Source(shelf.recipe(), Optional.of(shelf.shelf())));
        }
        sources.addAll(inputs.golems().size() > 1 ? sources.size() : 0, own);
        return sources;
    }

    /**
     * @return the methods the workshop would plan with if a machine were marked for every machine recipe among its tablets; empty if one is marked
     * for each already, so there is nothing beyond {@link #methodsOf(ServerLevel, Workshop)}
     */
    static Optional<List<Method>> methodsWithEveryMachine(ServerLevel level, Workshop workshop) {
        Inputs inputs = known(level, workshop).inputs();
        if (!inputs.marked().contains(false)) {
            return Optional.empty();
        }
        Map<String, Method> methods = new LinkedHashMap<>();
        for (Method method : methodsFrom(level, Optional.of(workshop), sourcesOf(level, inputs), true)) {
            methods.putIfAbsent(method.id(), method);
        }
        return Optional.of(List.copyOf(methods.values()));
    }

    private static void addMarked(ServerLevel level, Workshop workshop, WorkshopRecipe recipe, List<Boolean> marked) {
        if (recipe instanceof MachineRecipe machine) {
            marked.add(MachineBatches.markedFor(level, workshop, machine).isPresent());
        }
    }

    /**
     * The methods one golem makes things with in one step, in the order of its recipe sources, see {@link WorkshopRecipes#sourcesFor}. A method's name
     * is the same for every golem and for the workshop's union, see {@link #nameOf}.
     */
    public static List<Method> methodsOf(ServerLevel level, GolemEntity golem) {
        return methodsFrom(level, WorkshopBoards.boardWorkshopOf(level, golem), WorkshopRecipes.sourcesFor(level, golem), false);
    }

    /**
     * The methods of the usable sources, in their order.
     */
    private static List<Method> methodsFrom(ServerLevel level, Optional<Workshop> workshop, List<WorkshopRecipes.Source> sources,
                                            boolean unmarkedToo) {
        List<Usable> usable = new ArrayList<>();
        for (WorkshopRecipes.Source source : sources) {
            usableOf(level, workshop, source, unmarkedToo).ifPresent(usable::add);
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
     * The name of a recipe, saved with the steps that use it: the result's id, where the tablet is (the shelf's position, or "own" for a golem's), and
     * a digest of the recipe itself. Two tablets with the same result are two names, and golems with the same tablet share one. The saved form of a
     * recipe lists its keys in order, so the digest is the same after a restart.
     */
    private static String nameOf(ServerLevel level, WorkshopRecipes.Source source) {
        DynamicOps<Tag> ops = level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        DataResult<Tag> saved = source.recipe() instanceof MachineRecipe machine
                ? MachineRecipe.CODEC.encodeStart(ops, machine)
                : TabletRecipe.CODEC.encodeStart(ops, (TabletRecipe) source.recipe());
        String where = source.shelf().map(shelf -> Long.toString(shelf.asLong())).orElse("own");
        String suffix = "#" + where + "/" + Integer.toHexString(saved.getOrThrow().toString().hashCode());
        String result = BuiltInRegistries.ITEM.getKey(source.recipe().result().getItem()).toString();
        return result.substring(0, Math.min(result.length(), ProductionLimits.MAX_ID - suffix.length())) + suffix;
    }
    /**
     * The usable form of one recipe source: empty if the source is not usable now, a machine recipe without a marked machine unless those are asked
     * for too, or a recipe whose ingredients no longer resolve.
     */
    private static Optional<Usable> usableOf(ServerLevel level, Optional<Workshop> workshop, WorkshopRecipes.Source source, boolean unmarkedToo) {
        WorkshopRecipe recipe = source.recipe();
        boolean machine = recipe instanceof MachineRecipe;
        if (machine && !unmarkedToo
                && (workshop.isEmpty() || MachineBatches.markedFor(level, workshop.get(), (MachineRecipe) recipe).isEmpty())) {
            return Optional.empty();
        }

        Optional<List<WorkshopRecipe.Cell>> ingredients = recipe.ingredientCells(level);
        if (ingredients.isEmpty()) {
            return Optional.empty();
        }

        return Optional.of(new Usable(recipe, machine, ingredients.get(), nameOf(level, source)));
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
