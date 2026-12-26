// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.Config;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanner;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Carry;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Cell;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Method;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLimits;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLoad;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlan;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlanner;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloContents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * The operations on the productions: the only place that changes them. A production is saved in {@link Workshops}, one per order, and its silos are
 * owned by its order while it lasts. Every change keeps the rules of {@link Production#problem()}.
 * <p>
 * The reserved items are never stored: they are what the collecting productions still have to collect, see {@link #reserved}.
 */
public final class Productions {

    /**
     * The workshops that a test switched on by hand, by id. Such a workshop crafts its steps only when the test says so too, see
     * {@link #CRAFTING_FOR_TESTS}. Transient, and always empty in a game.
     */
    private static final Set<UUID> ENABLED_FOR_TESTS = new HashSet<>();

    /**
     * The workshops that a test switched off, by id. Transient, and always empty in a game.
     */
    private static final Set<UUID> DISABLED_FOR_TESTS = new HashSet<>();

    private Productions() {
    }

    /**
     * Turns the production feature on for one workshop, for the gametests. Its golems collect, and craft only after {@link #enableCraftingFor}.
     */
    public static void enableFor(UUID workshop) {
        ENABLED_FOR_TESTS.add(workshop);
    }

    /**
     * Turns the production feature off for one workshop, for the gametests. Other workshops, and scenes running at the same time, are not changed.
     */
    public static void disableFor(UUID workshop) {
        DISABLED_FOR_TESTS.add(workshop);
    }

    /**
     * @return whether the feature is on for the workshop, see {@link Config#MULTI_STEP_CRAFTING}
     */
    public static boolean enabledFor(UUID workshop) {
        return !DISABLED_FOR_TESTS.contains(workshop) && (ENABLED_FOR_TESTS.contains(workshop) || Config.MULTI_STEP_CRAFTING.get());
    }

    /**
     * The workshops whose golems craft the steps of their productions, although a test switched them on by hand: the second level of the switch,
     * after {@link #enableFor}. A production of such a workshop without it stops at its collected items. Transient, and only the gametests set it.
     */
    private static final Set<UUID> CRAFTING_FOR_TESTS = new HashSet<>();

    /**
     * Turns crafting on for one workshop, for the gametests. The workshop must also have {@link #enableFor} set.
     */
    public static void enableCraftingFor(UUID workshop) {
        CRAFTING_FOR_TESTS.add(workshop);
    }

    /**
     * @return whether the golems of the workshop craft the steps of its productions
     */
    public static boolean craftingEnabledFor(UUID workshop) {
        return enabledFor(workshop) && (!ENABLED_FOR_TESTS.contains(workshop) || CRAFTING_FOR_TESTS.contains(workshop));
    }

    /**
     * The plan depth of a workshop without a planning desk: the steps beyond it are not planned, see {@link ProductionPlanner}.
     */
    public static final int DEPTH = 2;
    /**
     * The plan depth with a planning desk, by the research the workshop's owner has, see {@link WorkshopResearch}.
     */
    private static final int[] DESK_DEPTHS = {3, 5, ProductionLimits.MAX_DEPTH};

    /**
     * The plan depth of each workshop that a test gave another one, see {@link #depthOf}.
     */
    private static final Map<UUID, Integer> DEPTHS_FOR_TESTS = new HashMap<>();

    /**
     * Gives one workshop another plan depth, for the gametests.
     */
    public static void depthFor(UUID workshop, int depth) {
        DEPTHS_FOR_TESTS.put(workshop, depth);
    }

    /**
     * @return the plan depth of the workshop's productions: {@link #DEPTH} without a loaded planning desk, deeper with one, and deeper again with
     * the owner's research
     */
    public static int depthOf(ServerLevel level, Workshop workshop) {
        Integer test = DEPTHS_FOR_TESTS.get(workshop.id());
        if (test != null) {
            return test;
        }
        if (loadedDesks(level, workshop) == 0) {
            return DEPTH;
        }
        int research = WorkshopResearch.levelOf(level, workshop);
        return DESK_DEPTHS[Math.clamp(research, 0, DESK_DEPTHS.length - 1)];
    }

    private static int loadedDesks(ServerLevel level, Workshop workshop) {
        ServerLevel own = ownLevelOf(level, workshop);
        int desks = 0;
        for (WorkshopPart part : workshop.parts()) {
            if (part.kind() == PartKind.DESK && own.isLoaded(part.pos())) {
                desks++;
            }
        }
        return desks;
    }

    /**
     * What the start of a production said, in the order the checks run, see {@link #tryStart}.
     */
    public enum Start {
        /** The feature is off for the workshop: nothing is planned or changed. */
        DISABLED,
        /**
         * The workshop has no loaded silo, no live storage, or no loaded golem to plan with; or the plan has a craft step and there is no loaded work
         * mat.
         */
        NO_PARTS,
        /** The plan is complete, and the workshop lost its silo, see {@link #siloMissing}. */
        NO_SILO,
        /** Every place of the workshop is taken by a collecting or crafting production, see {@link #placesOf} and {@link #collectingIn}. */
        NO_PLACE,
        /** Crafting in one step covers the whole free amount: the golems craft the order as they do without a production. */
        NOT_NEEDED,
        /** The order has golem claims or machine batches running: the production starts once they are done. */
        BUSY,
        /** Some items are neither in the storage nor craftable within the depth: the plan names them. */
        MISSING,
        /** The plan is beyond the bounds of the planner. */
        TOO_LARGE,
        /** The silos of the workshop do not hold the plan's space: the result says how much is needed and how much is free. */
        NO_SILO_SPACE,
        /** The production is saved and its silos are owned by the order. */
        STARTED
    }

    /**
     * The result of {@link #tryStart}.
     *
     * @param start  the reason, see {@link Start}
     * @param needed the silo space the plan needs, for a plan that was made; zero otherwise
     * @param free   the free silo space of the workshop's silos, for {@link Start#NO_SILO_SPACE}; zero otherwise
     * @param lacking the raw items the storage does not hold, for {@link Start#MISSING}; empty otherwise
     */
    public record Result(Start start, int needed, int free, List<Amount> lacking) {

        Result(Start start, int needed, int free) {
            this(start, needed, free, List.of());
        }

        static Result of(Start start) {
            return new Result(start, 0, 0);
        }
    }

    /**
     * A silo with free space: its position, and how many items fit in it.
     *
     * @param pos  the lower position of the silo
     * @param free how many items fit
     */
    public record Space(BlockPos pos, int free) {
    }

    /**
     * How many starts reached their plans, for the tests: one for each start that planned, see {@link #tryStart}. Its two planner calls count as one.
     */
    private static int plans;

    /**
     * @return how many plans the productions made so far, see {@link #plans}
     */
    public static int plans() {
        return plans;
    }

    /**
     * Whether an order that has no production lacks nothing but a marked machine: with the machines that are marked its plan is not complete, and with
     * a machine for every machine recipe it is. A golem that makes the order in one step does not see this, when only an inner step needs the machine.
     * The answer is kept for a second, as the board asks for it over and over.
     */
    static boolean needsAMachine(ServerLevel level, Workshop workshop, Order order) {
        if (!enabledFor(workshop.id())) {
            return false;
        }
        long now = level.getGameTime();
        MachineCheck kept = MACHINE_CHECKS.get(order.id());
        if (kept != null && now < kept.until()) {
            return kept.needed();
        }

        Optional<UUID> storage = WorkshopBoards.liveStorage(level, workshop);
        Optional<List<Method>> every = WorkshopProductions.methodsWithEveryMachine(level, workshop);
        boolean needed = false;
        if (storage.isPresent() && every.isPresent()) {
            List<ContainerLink> links = SharedStorages.of(level).links(storage.get()).orElse(List.of());
            List<ItemStack> stock = CraftPlanner.pool(new StorageIndex(level, Workplace.EMPTY.withLinks(links)).surplus(), order.result());
            int depth = depthOf(level, workshop);
            needed = planFor(stock, every.get(), order, depth).outcome() == ProductionPlan.Outcome.COMPLETE
                    && planFor(stock, WorkshopProductions.methodsOf(level, workshop), order, depth).outcome() != ProductionPlan.Outcome.COMPLETE;
        }
        MACHINE_CHECKS.values().removeIf(check -> check.until() <= now);
        MACHINE_CHECKS.put(order.id(), new MachineCheck(now + TICKS_PER_SECOND, needed));
        return needed;
    }

    /**
     * An answer of {@link #needsAMachine}, and until which game time it is kept.
     */
    private record MachineCheck(long until, boolean needed) {
    }

    private static final Map<UUID, MachineCheck> MACHINE_CHECKS = new HashMap<>();

    /**
     * @return the outstanding raw materials of the production that its storage lacks, with the missing counts; empty when the storage holds them all
     */
    public static List<Amount> missingOf(ServerLevel level, Production production) {
        List<ContainerLink> links = SharedStorages.of(level).links(production.storage()).orElse(List.of());
        List<CraftContainer> containers = new StorageIndex(level, Workplace.EMPTY.withLinks(links)).supplies();
        List<Amount> missing = new ArrayList<>();
        for (Amount amount : inStorage(production)) {
            int held = 0;
            for (CraftContainer container : containers) {
                held += countExact(container.handler(), amount.item());
            }
            if (held < amount.count()) {
                missing.add(new Amount(amount.item(), amount.count() - held));
            }
        }
        return missing;
    }

    /**
     * The linked containers of a storage, in the order of its links, resolved once per tick and revision of the storage: a reservation of many containers
     * and kinds in one tick indexes the storage once. The counts are read live, so a change of the contents is seen at once; only the containers
     * themselves are kept for the tick.
     */
    private record Resolved(long tick, long revision, List<CraftContainer> containers) {
    }

    /**
     * The containers of each storage, resolved for the tick, see {@link #linkedContainers}. Cleared with the server, see {@link #forgetAll}.
     */
    private static final Map<UUID, Resolved> RESOLVED = new HashMap<>();

    /**
     * @return the linked containers of the storage in the order of its links, see {@link Resolved}: built with a {@link StorageIndex} once per tick
     */
    public static List<CraftContainer> linkedContainers(ServerLevel level, GolemEntity golem) {
        Optional<UUID> storage = golem.sharedStorage();
        if (storage.isPresent()) {
            return linkedContainers(level, storage.get());
        }
        return golem.getWorkplace(level).map(workplace -> CraftPlanning.linked(level, workplace)).orElse(List.of());
    }

    static List<CraftContainer> linkedContainers(ServerLevel level, UUID storage) {
        long tick = level.getGameTime();
        long revision = SharedStorages.of(level).revision(storage);
        Resolved resolved = RESOLVED.get(storage);
        if (resolved != null && resolved.tick() == tick && resolved.revision() == revision) {
            return resolved.containers();
        }

        List<ContainerLink> links = SharedStorages.of(level).links(storage).orElse(List.of());
        List<CraftContainer> containers = new StorageIndex(level, Workplace.EMPTY.withLinks(links)).linked();
        RESOLVED.put(storage, new Resolved(tick, revision, containers));
        INDEXES.merge(storage, 1, Integer::sum);
        return containers;
    }

    /**
     * How many times each storage was indexed for the reservations, see {@link #linkedContainers}. Counted per storage, so a scene counts its own
     * storage only, whatever the other scenes do at the same time. Kept for the gametests.
     */
    private static final Map<UUID, Integer> INDEXES = new HashMap<>();

    /**
     * @return how many times the storage was indexed for the reservations, see {@link #INDEXES}
     */
    public static int indexesOf(UUID storage) {
        return INDEXES.getOrDefault(storage, 0);
    }

    /**
     * How many of the kind the container holds are reserved for the collecting productions of its storage. The storage's outstanding amount of the kind
     * is charged to its containers in the order of its links: each takes what it holds, up to what is left. Players can still take the items; only the
     * golems' availability (see {@link CraftPlanning#takeable} and {@link CraftPlanning#surplus}) is reduced by this amount.
     *
     * @return the reserved count in this container; zero when no collecting production holds the container's storage
     */
    public static int reservedAt(ServerLevel level, CraftContainer container, ItemStack kind) {
        return reservedAt(level, container.key(), kind, Optional.empty());
    }

    /**
     * @return the reserved count of the kind in the container at the canonical position, see {@link #reservedAt(ServerLevel, CraftContainer, ItemStack)}:
     * what every storage that links the container as a supply charges to it
     */
    public static int reservedAt(ServerLevel level, BlockPos key, ItemStack kind) {
        return reservedAt(level, key, kind, Optional.empty());
    }

    /**
     * @return how many of the kind the collecting productions reserve in the container, except the production of the order, see
     * {@link #reservedAt(ServerLevel, CraftContainer, ItemStack)}
     */
    private static int reservedAt(ServerLevel level, BlockPos key, ItemStack kind, Optional<UUID> except) {
        // Only the productions of this level's workshops, in a storage of this level's dimension: the same position in another dimension is another chest
        List<Production> collecting = Workshops.of(level).productions().stream()
                .filter(production -> production.stage() == Production.Stage.COLLECTING)
                .filter(production -> except.map(order -> !production.order().equals(order)).orElse(true))
                .filter(production -> ownedBy(level, Workshops.of(level).get(production.workshop())))
                .filter(production -> SharedStorages.of(level).dimension(production.storage()).equals(Optional.of(level.dimension())))
                .toList();
        if (collecting.isEmpty()) {
            return 0;
        }

        int reserved = 0;
        for (UUID storage : collecting.stream().map(Production::storage).distinct().toList()) {
            // Raw materials come from the supply containers only, so only they are charged
            List<CraftContainer> ordered = linkedContainers(level, storage).stream().filter(CraftContainer::supply).toList();
            if (ordered.stream().anyMatch(found -> found.key().equals(key))) {
                reserved += chargesOf(level, storage, ordered, collecting, kind, except).getOrDefault(key, 0);
            }
        }
        return reserved;
    }

    /**
     * What the reservations of one kind charge to each container of a storage, and the state of the productions and the tick it was summed in.
     */
    private record Charges(long tick, int revision, Map<BlockPos, Integer> byContainer) {
    }

    private record ChargesKey(UUID storage, ItemResource kind, Optional<UUID> except) {
    }

    private static final Map<ChargesKey, Charges> CHARGES = new HashMap<>();

    /**
     * The charges of {@link #reservedAt} for every container of the storage, summed once in a tick and again after a production changed.
     */
    private static Map<BlockPos, Integer> chargesOf(ServerLevel level, UUID storage, List<CraftContainer> ordered, List<Production> collecting,
                                                    ItemStack kind, Optional<UUID> except) {
        ChargesKey key = new ChargesKey(storage, ItemResource.of(kind), except);
        long tick = level.getGameTime();
        int revision = Workshops.of(level).productionRevision();
        Charges kept = CHARGES.get(key);
        if (kept != null && kept.tick() == tick && kept.revision() == revision) {
            return kept.byContainer();
        }

        TickCost.count(TickCost.Work.RESERVATION_SUM, storage);
        int remaining = 0;
        for (Production production : collecting) {
            if (production.storage().equals(storage)) {
                for (Amount amount : inStorage(production)) {
                    if (ItemStack.isSameItemSameComponents(amount.item(), kind)) {
                        remaining += amount.count();
                    }
                }
            }
        }

        Map<BlockPos, Integer> charges = new HashMap<>();
        for (CraftContainer found : ordered) {
            if (remaining <= 0) {
                break;
            }
            int charge = Math.min(remaining, countExact(found.handler(), kind));
            charges.put(found.key(), charge);
            remaining -= charge;
        }
        CHARGES.put(key, new Charges(tick, revision, charges));
        return charges;
    }
    /**
     * @return how many items of exactly the kind the handler holds: the plan's rule, see {@link ItemStack#isSameItemSameComponents}. A damaged or named
     * stack of the same item is another kind.
     */
    private static int countExact(ResourceHandler<ItemResource> handler, ItemStack kind) {
        int count = 0;
        for (int slot = 0; slot < handler.size(); slot++) {
            ItemResource resource = handler.getResource(slot);
            if (!resource.isEmpty() && ItemStack.isSameItemSameComponents(resource.toStack(), kind)) {
                count += handler.getAmountAsInt(slot);
            }
        }
        return count;
    }

    /**
     * How many places the workshop has: one without a planning desk, and one for each loaded desk beyond that. A collecting production takes a place.
     */
    public static int placesOf(ServerLevel level, Workshop workshop) {
        return Math.max(1, loadedDesks(level, workshop));
    }

    /**
     * Whether the level is the one the workshop lives in: the dimension of its board. A workshop with no board, or none that is known, lives in the
     * overworld, so its productions are resolved once, by the overworld.
     *
     * @param workshop the workshop, or empty when it is gone, which lives in the overworld too
     */
    static boolean ownedBy(ServerLevel level, Optional<Workshop> workshop) {
        ResourceKey<Level> dimension = workshop.flatMap(Workshop::board).map(GlobalPos::dimension).orElse(Level.OVERWORLD);
        return dimension.equals(level.dimension());
    }

    /**
     * @return the level the workshop lives in, see {@link #ownedBy}, found from any level of the server
     */
    static ServerLevel ownLevelOf(ServerLevel level, Workshop workshop) {
        ServerLevel own = workshop.board().map(board -> level.getServer().getLevel(board.dimension())).orElse(null);
        return own == null ? level : own;
    }

    /**
     * Asks whether the order can be made as a production now, and starts it when it can. The checks run in this order, and the first that fails is the
     * result: the feature is on for the workshop; the order has no production yet; the workshop has a loaded silo, a live storage and a loaded golem to
     * plan with; a place is free; no golem covers the whole free amount in one step; the order has no claims or batches running; the plan from the
     * tablets of all golems and shelves (see {@link WorkshopProductions#methodsOf(ServerLevel, Workshop)}), {@link #depthOf} steps deep, is complete; a
     * plan with a craft step has a loaded work mat, which machine steps do not need; and the silos have the plan's space, chosen by
     * {@link #chooseSilos}.
     * <p>
     * A start changes the silos (owned by the order) and saves the production, collecting. Nothing else changes.
     *
     * @param level    the level the workshop is saved in
     * @param workshop the workshop of the order
     * @param order    the order, open in the workshop
     * @return the result, see {@link Result}
     */
    public static Result tryStart(ServerLevel level, Workshop workshop, Order order) {
        return tryStart(level, workshop, order, Optional.empty());
    }

    /**
     * What {@link #tryStart} would say for the order once the given production were gone and had given back what it holds: its place, its silos and
     * the items it reserved or collected would be free. Nothing is started or changed.
     */
    static Result wouldStart(ServerLevel level, Workshop workshop, Order order, Production gone) {
        return tryStart(level, workshop, order, Optional.of(gone));
    }

    private static Result tryStart(ServerLevel level, Workshop workshop, Order order, Optional<Production> gone) {
        if (!enabledFor(workshop.id())) {
            return Result.of(Start.DISABLED);
        }
        if (!ownedBy(level, Optional.of(workshop))) {
            return Result.of(Start.NO_PARTS);
        }
        if (of(level, order.id()).isPresent()) {
            return Result.of(Start.BUSY);
        }

        Optional<UUID> storage = WorkshopBoards.liveStorage(level, workshop);
        List<BlockPos> silos = loadedSilos(level, workshop);
        List<GolemEntity> golems = OrderAccounting.craftingGolems(level, workshop);
        // A workshop that lost its silo still plans, so its order can tell that apart from missing items
        boolean noSilo = silos.isEmpty() && siloMissing(level, workshop);
        if (storage.isEmpty() || (silos.isEmpty() && !noSilo) || golems.isEmpty()) {
            return Result.of(Start.NO_PARTS);
        }

        int taken = collectingIn(level, workshop.id()) - (gone.isPresent() ? 1 : 0);
        // The silo comes before a place: without one a free place changes nothing
        if (!noSilo && (taken >= placesOf(level, workshop) || (gone.isEmpty() && !Workshops.of(level).hasRoomForProduction()))) {
            return Result.of(Start.NO_PLACE);
        }

        List<ItemStack> stock = new ArrayList<>(stockOf(level, storage.get(), order.result()));
        if (gone.isPresent()) {
            gone.get().plan().raw().forEach(raw -> stock.add(raw.item().copyWithCount(raw.count())));
        } else {
            plans++;
        }
        if (coveredInOneStep(level, golems, stock, order.result(), order.remaining())) {
            return Result.of(Start.NOT_NEEDED);
        }

        if (OrderAccounting.claimed(level, workshop, order.id()) > 0
                || MachineBatches.batchesForOrder(level, workshop.id(), order.id()).stream().anyMatch(batch -> batch.claim() > 0)) {
            return Result.of(Start.BUSY);
        }

        List<Method> methods = WorkshopProductions.methodsOf(level, workshop);
        ProductionPlan plan = planFor(stock, methods, order, depthOf(level, workshop));
        if (plan.outcome() == ProductionPlan.Outcome.MISSING) {
            return new Result(Start.MISSING, 0, 0, lacking(stock, methods, plan, order, depthOf(level, workshop)));
        }
        if (plan.outcome() == ProductionPlan.Outcome.TOO_LARGE) {
            // Without a silo a plan that is too large would not be possible with one either: nothing to say about the silo
            return Result.of(noSilo ? Start.NO_PARTS : Start.TOO_LARGE);
        }
        // The silo is named before a mat, in the order a player fixes them
        if (noSilo) {
            return Result.of(Start.NO_SILO);
        }
        if (plan.steps().stream().anyMatch(step -> !step.machine())
                && workshop.parts().stream().noneMatch(part -> part.kind() == PartKind.MAT && level.isLoaded(part.pos()))) {
            return Result.of(Start.NO_PARTS);
        }

        List<Space> spaces = freeSpaces(level, silos);
        if (gone.isPresent()) {
            for (BlockPos pos : gone.get().silos()) {
                siloAt(level, pos).ifPresent(silo -> spaces.add(new Space(pos, silo.freeSpace() + silo.used())));
            }
        }
        int free = spaces.stream().mapToInt(Space::free).sum();
        Optional<List<BlockPos>> chosen = chooseSilos(spaces, plan.silo());
        if (chosen.isEmpty()) {
            return new Result(Start.NO_SILO_SPACE, plan.silo(), free);
        }
        if (gone.isPresent()) {
            return new Result(Start.STARTED, plan.silo(), free);
        }

        for (BlockPos pos : chosen.get()) {
            siloAt(level, pos).orElseThrow().setOwner(Optional.of(order.id()));
        }
        Workshops data = Workshops.of(level);
        data.putProduction(new Production(order.id(), workshop.id(), storage.get(), plan, Production.Stage.COLLECTING, chosen.get(), List.of()));
        data.wake(workshop.id());
        return new Result(Start.STARTED, plan.silo(), free);
    }

    /**
     * A plan that misses items, made again as if they were there: it shows the steps, and what it takes beyond the real stock is what is missing.
     * <p>
     * First every raw item that no method makes is added to the stock. The plan's own list of missing items is not enough for that: it explains each
     * cell of a recipe on its own, so cells that each find the stock enough name nothing but the target itself. That list is the second try, for plans
     * that stop at the depth limit.
     */
    static ProductionPlan completed(List<ItemStack> stock, List<Method> methods, ProductionPlan missing, ItemStack item, int amount, int depth) {
        ProductionPlan plan = planWith(stock, rawItems(methods, item), methods, item, amount, depth);
        if (plan.outcome() == ProductionPlan.Outcome.COMPLETE) {
            return plan;
        }
        List<ItemStack> named = missing.missing().stream().map(lacking -> lacking.item().copyWithCount(lacking.count())).toList();
        return planWith(stock, named, methods, item, amount, depth);
    }

    private static ProductionPlan planWith(List<ItemStack> stock, List<ItemStack> added, List<Method> methods, ItemStack item, int amount, int depth) {
        List<ItemStack> augmented = new ArrayList<>(stock);
        augmented.addAll(added);
        return ProductionPlanner.plan(augmented, methods, item, amount, depth, ProductionLimits.DEFAULT_WORK).plan();
    }

    /**
     * @return the items at the ends of the recipes that lead to the target: for each cell of which no option is made, its first option, in any amount.
     * A cell with an option that is made adds nothing, so the plan crafts it and does not take another of the cell's items for granted
     */
    private static List<ItemStack> rawItems(List<Method> methods, ItemStack target) {
        List<ItemStack> raw = new ArrayList<>();
        List<ItemStack> open = new ArrayList<>(List.of(target));
        for (int next = 0; next < open.size(); next++) {
            ItemStack made = open.get(next);
            for (Method method : methods) {
                if (method.problem().isPresent() || !ItemStack.isSameItemSameComponents(method.result(), made)) {
                    continue;
                }
                for (Cell cell : method.cells()) {
                    List<ItemStack> craftable = cell.options().stream()
                            .filter(option -> methods.stream().anyMatch(other -> ItemStack.isSameItemSameComponents(other.result(), option)))
                            .toList();
                    for (ItemStack option : craftable) {
                        addOnce(open, option);
                    }
                    if (craftable.isEmpty() && !cell.options().isEmpty()) {
                        addOnce(raw, cell.options().getFirst());
                    }
                }
            }
        }
        return raw.stream().map(item -> item.copyWithCount(ProductionLimits.MAX_COUNT)).toList();
    }

    private static void addOnce(List<ItemStack> items, ItemStack item) {
        if (items.stream().noneMatch(found -> ItemStack.isSameItemSameComponents(found, item))) {
            items.add(item);
        }
    }

    private static List<Amount> lacking(List<ItemStack> stock, List<Method> methods, ProductionPlan missing, Order order, int depth) {
        ProductionPlan completed = completed(stock, methods, missing, order.result(), order.remaining(), depth);
        if (completed.outcome() != ProductionPlan.Outcome.COMPLETE) {
            // The list may name the target itself, which tells a player nothing: then the order's own ingredients are shown
            return missing.missing().stream().filter(amount -> !ItemStack.isSameItemSameComponents(amount.item(), order.result())).toList();
        }
        List<Amount> lacking = new ArrayList<>();
        for (Amount raw : completed.raw()) {
            int held = stock.stream().filter(stack -> ItemStack.isSameItemSameComponents(stack, raw.item())).mapToInt(ItemStack::getCount).sum();
            if (raw.count() > held) {
                lacking.add(new Amount(raw.item(), raw.count() - held));
            }
        }
        return lacking;
    }

    /**
     * Why the last ask started no production for the order, as the order's state, see {@link #ask}. A workshop without a loaded silo says only that it
     * lost its silo, see {@link #siloMissing}: else its orders are as they were without productions.
     */
    static Optional<OrderAccounting.State> refusalOf(ServerLevel level, Workshop workshop, Order order) {
        Asked asked = ASKED.get(order.id());
        if (asked == null || !enabledFor(workshop.id())) {
            return Optional.empty();
        }
        return switch (asked.result().start()) {
            // With a loaded silo, only a plan with a craft step and no mat lacks parts
            case NO_PARTS -> !loadedSilos(level, workshop).isEmpty()
                    && workshop.parts().stream().noneMatch(part -> part.kind() == PartKind.MAT && level.isLoaded(part.pos()))
                    ? Optional.of(OrderAccounting.State.NEEDS_MAT) : Optional.empty();
            case NO_SILO -> siloMissing(level, workshop) ? Optional.of(OrderAccounting.State.NEEDS_SILO) : Optional.empty();
            case NO_PLACE -> Optional.of(OrderAccounting.State.WAITING_PLACE);
            case NO_SILO_SPACE -> Optional.of(OrderAccounting.State.WAITING_SILO_SPACE);
            case TOO_LARGE -> Optional.of(OrderAccounting.State.PLAN_TOO_LARGE);
            default -> Optional.empty();
        };
    }

    /**
     * Whether the workshop lost its silo: it had one linked, and no linked silo stands. A linked silo that is not loaded may stand, so it is not
     * missing. A workshop that never linked a silo misses none.
     */
    private static boolean siloMissing(ServerLevel level, Workshop workshop) {
        return workshop.hadSilo() && workshop.parts().stream()
                .filter(part -> part.kind() == PartKind.SILO)
                .noneMatch(part -> !level.isLoaded(part.pos()) || siloAt(level, part.pos()).isPresent());
    }

    /**
     * @return the raw items the last ask found missing for a production of the order; empty when it did not find any
     */
    static List<Amount> lackingOf(UUID order) {
        Asked asked = ASKED.get(order);
        return asked == null || !enabledFor(asked.workshop()) ? List.of() : asked.result().lacking();
    }

    /**
     * @return what the containers of the storage give for an order of the item: a production collects from them only, so no golem's pouch is stock
     */
    static List<ItemStack> stockOf(ServerLevel level, UUID storage, ItemStack item) {
        List<ContainerLink> links = SharedStorages.of(level).links(storage).orElse(List.of());
        return CraftPlanner.pool(new StorageIndex(level, Workplace.EMPTY.withLinks(links)).surplus(), item);
    }

    /**
     * @return the free space of the silos a production may take: the empty ones that no order owns. A silo that still holds items of another order
     * is not chosen until it is empty
     */
    static List<Space> freeSpaces(ServerLevel level, List<BlockPos> silos) {
        List<Space> spaces = new ArrayList<>();
        for (BlockPos pos : silos) {
            Optional<SiloBlockEntity> silo = siloAt(level, pos);
            if (silo.isPresent() && silo.get().owner().isEmpty() && silo.get().used() == 0) {
                spaces.add(new Space(pos, silo.get().freeSpace()));
            }
        }
        return spaces;
    }

    /**
     * The silos to own for a plan that needs the given space: a single silo that holds all of it, the smallest that does, else the fewest silos, the
     * largest first. Among equals the lower position comes first. Silos without space are never chosen.
     *
     * @return the positions to own, in the order of the choice; empty when nothing is needed; and empty again when the spaces are too small
     */
    public static Optional<List<BlockPos>> chooseSilos(List<Space> spaces, int needed) {
        if (needed <= 0) {
            return Optional.of(List.of());
        }

        List<Space> usable = spaces.stream().filter(space -> space.free() > 0).toList();
        Optional<Space> single = usable.stream().filter(space -> space.free() >= needed).min(BY_WASTE);
        if (single.isPresent()) {
            return Optional.of(List.of(single.get().pos()));
        }

        List<Space> largest = usable.stream().sorted(BY_SIZE).toList();
        List<BlockPos> chosen = new ArrayList<>();
        int total = 0;
        for (Space space : largest) {
            chosen.add(space.pos());
            total += space.free();
            if (total >= needed) {
                return Optional.of(List.copyOf(chosen));
            }
        }
        return Optional.empty();
    }

    /**
     * The smallest space first, then the lower position: the least waste for a single silo.
     */
    private static final Comparator<Space> BY_WASTE = Comparator.comparingInt(Space::free).thenComparing(Productions::byPosition);

    /**
     * The largest space first, then the lower position: the fewest silos for a plan that takes several.
     */
    private static final Comparator<Space> BY_SIZE = Comparator.comparingInt(Space::free).reversed().thenComparing(Productions::byPosition);

    private static int byPosition(Space a, Space b) {
        return Comparator.comparingInt((Space space) -> space.pos().getX()).thenComparingInt(space -> space.pos().getY())
                .thenComparingInt(space -> space.pos().getZ()).compare(a, b);
    }

    /**
     * The loaded silos of the workshop, at their lower positions, in the order the workshop links them.
     */
    static List<BlockPos> loadedSilos(ServerLevel level, Workshop workshop) {
        List<BlockPos> silos = new ArrayList<>();
        for (WorkshopPart part : workshop.parts()) {
            if (part.kind() == PartKind.SILO && siloAt(level, part.pos()).isPresent()) {
                silos.add(part.pos());
            }
        }
        return silos;
    }

    /**
     * @return how many productions of the workshop hold a place: the collecting and the crafting ones, each takes one of its places. A returning
     * production holds none: its items only wait to go back to the storage
     */
    static int collectingIn(ServerLevel level, UUID workshop) {
        return (int) Workshops.of(level).productions().stream()
                .filter(production -> production.workshop().equals(workshop)
                        && (production.stage() == Production.Stage.COLLECTING || production.stage() == Production.Stage.CRAFTING
                        || production.stage() == Production.Stage.DELIVERING))
                .count();
    }

    /**
     * Plans what is left of the order from the stock with the methods, see {@link #tryStart}.
     */
    private static ProductionPlan planFor(List<ItemStack> stock, List<Method> methods, Order order, int depth) {
        return ProductionPlanner.plan(stock, methods, order.result(), order.remaining(), depth, ProductionLimits.DEFAULT_WORK).plan();
    }

    /**
     * @return whether one of the golems makes the amount of the item in one step, from its own tablet and the shelves. Golems with the same
     * recipes are asked once
     */
    static boolean coveredInOneStep(ServerLevel level, List<GolemEntity> golems, List<ItemStack> stock, ItemStack item, int amount) {
        Set<List<String>> asked = new HashSet<>();
        for (GolemEntity golem : golems) {
            List<Method> methods = WorkshopProductions.methodsOf(level, golem);
            if (asked.add(methods.stream().map(Method::id).toList())
                    && ProductionPlanner.plan(stock, methods, item, amount, 1, ProductionLimits.DEFAULT_WORK).plan().outcome()
                    == ProductionPlan.Outcome.COMPLETE) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return the production that makes the order's items, if one is kept
     */
    public static Optional<Production> of(ServerLevel level, UUID order) {
        return Workshops.of(level).production(order);
    }

    /**
     * @return how many items the silos of the production hold, of all kinds: the progress the board shows while it collects
     */
    public static int collectedTotal(Production production) {
        return production.collected().stream().mapToInt(Amount::count).sum();
    }

    /**
     * @return how many items the loaded silos of the production hold, of all kinds: what a returning production still gives back. Unlike the collected
     * count, this is the truth from crafting on, so the board shows it for a returning production
     */
    public static int siloedTotal(ServerLevel level, Production production) {
        int total = 0;
        for (BlockPos pos : production.silos()) {
            total += siloAt(level, pos).map(SiloBlockEntity::used).orElse(0);
        }
        return total;
    }

    /**
     * @return how many items the plan takes from the storage, of all kinds: the total the board shows the progress against
     */
    public static int neededTotal(Production production) {
        return production.plan().raw().stream().mapToInt(Amount::count).sum();
    }

    /**
     * @return what the production still has to collect, per kind: its plan's raw items minus what it collected. Kinds with nothing left are not listed.
     * Carried items count as outstanding: they are still to go into a silo, see {@link #inStorage} for what is still in the storage. Only a collecting
     * production has anything outstanding: the collected count is not kept after it.
     */
    public static List<Amount> outstanding(Production production) {
        List<Amount> outstanding = new ArrayList<>();
        if (production.stage() != Production.Stage.COLLECTING) {
            return outstanding;
        }
        for (Amount raw : production.plan().raw()) {
            int left = raw.count() - production.collectedOf(raw.item());
            if (left > 0) {
                outstanding.add(new Amount(raw.item(), left));
            }
        }
        return outstanding;
    }

    /**
     * @return what the storage still holds for the production, per kind: the outstanding amount minus what the golems carry. Only these items are
     * reserved in the storage, and only these are missing from it. Kinds with nothing left are not listed.
     */
    public static List<Amount> inStorage(Production production) {
        List<Amount> inStorage = new ArrayList<>();
        if (production.stage() != Production.Stage.COLLECTING) {
            return inStorage;
        }
        for (Amount raw : production.plan().raw()) {
            int left = raw.count() - production.collectedOf(raw.item()) - production.carriedOf(raw.item());
            if (left > 0) {
                inStorage.add(new Amount(raw.item(), left));
            }
        }
        return inStorage;
    }

    /**
     * Sets what one golem carries for the production: the count of the kind, replacing what the golem carried before, or none for a count of zero.
     * One golem carries one kind at a time. The record keeps its rules, see {@link Production#problem()}; a change that breaks them is refused.
     *
     * @return whether the record changed
     */
    public static boolean setCarry(ServerLevel level, UUID order, UUID golem, ItemStack kind, int count) {
        Workshops data = Workshops.of(level);
        Optional<Production> found = data.production(order);
        if (found.isEmpty() || kind.isEmpty() || count < 0) {
            return false;
        }

        List<Carry> carried = new ArrayList<>();
        for (Carry carry : found.get().carried()) {
            if (!carry.golem().equals(golem)) {
                carried.add(carry);
            }
        }
        if (count > 0) {
            carried.add(new Carry(golem, kind, count));
        }

        Production changed = found.get().withCarried(carried);
        if (changed.problem().isPresent()) {
            return false;
        }
        data.putProduction(changed);
        return true;
    }

    /**
     * @return how many of the kind a golem of the order may take from the container: the count, minus the stock target, minus what the other collecting
     * productions reserve in it. The order's own reservation is not counted: its golems take its own raw items.
     */
    public static int takeableBy(ServerLevel level, CraftContainer container, ItemStack kind, UUID order) {
        return Math.max(0, CraftPlanning.countKind(container.handler(), kind) - CraftPlanning.targetOf(level, container, kind)
                - reservedAt(level, container.key(), kind, Optional.of(order)));
    }

    /**
     * @return the linked containers of the production's storage, in the order of its links: where its items can go back to
     */
    public static List<CraftContainer> containersOf(ServerLevel level, Production production) {
        return linkedContainers(level, production.storage());
    }

    /**
     * @return the supply containers of the production's storage, in the order of its links: the containers a golem takes its raw items from
     */
    public static List<CraftContainer> suppliesOf(ServerLevel level, Production production) {
        return containersOf(level, production).stream().filter(CraftContainer::supply).toList();
    }

    /**
     * @return the productions of the workshop that are collecting, in the order of the workshop's orders: the order's place is its priority
     */
    public static List<Production> collectingFor(ServerLevel level, Workshop workshop) {
        List<Production> found = new ArrayList<>();
        if (!ownedBy(level, Optional.of(workshop))) {
            return found;
        }
        for (Order order : workshop.producingOrders()) {
            Optional<Production> production = of(level, order.id());
            if (production.isPresent() && production.get().stage() == Production.Stage.COLLECTING) {
                found.add(production.get());
            }
        }
        return found;
    }

    /**
     * @return the loaded silo of the production that is owned by the order and has room, the nearest to the golem that it has not given up; empty if
     * none has room
     */
    public static Optional<BlockPos> siloWithRoom(ServerLevel level, Production production, GolemEntity golem) {
        return production.silos().stream()
                .filter(pos -> siloHasRoom(level, production.order(), pos))
                .min(reachableFirst(golem));
    }

    /**
     * The nearest position to the golem first, and the ones it gave up last, see {@link MoveToAndInteract#isUnreachable}.
     */
    static Comparator<BlockPos> reachableFirst(GolemEntity golem) {
        return Comparator.<BlockPos, Boolean>comparing(pos -> MoveToAndInteract.isUnreachable(golem, pos))
                .thenComparingDouble(pos -> pos.distSqr(golem.blockPosition()));
    }

    /**
     * @return whether the golem gave up every silo of the production, so it can do nothing with its items
     */
    static boolean silosOutOfReach(GolemEntity golem, Production production) {
        return !production.silos().isEmpty() && production.silos().stream().allMatch(pos -> MoveToAndInteract.isUnreachable(golem, pos));
    }

    /**
     * @return the golems that claim raw items of the order now
     */
    static List<UUID> claimants(UUID order) {
        return CLAIMS.entrySet().stream().filter(entry -> entry.getValue().order().equals(order)).map(Map.Entry::getKey).toList();
    }

    /**
     * @return whether the level's workshops hold any production: without one, the collecting behaviour does nothing but this check
     */
    public static boolean hasAnyProduction(ServerLevel level) {
        return !Workshops.of(level).productions().isEmpty();
    }

    /**
     * @return whether the silo at the position is loaded, owned by the order and has room for an item
     */
    public static boolean siloHasRoom(ServerLevel level, UUID order, BlockPos pos) {
        return siloAt(level, pos).map(silo -> silo.owner().equals(Optional.of(order)) && silo.freeSpace() > 0).orElse(false);
    }

    /**
     * @return whether a silo of the production is in an unloaded chunk: the production may have room there, and cannot be asked yet
     */
    public static boolean hasUnloadedSilo(ServerLevel level, Production production) {
        return production.silos().stream().anyMatch(pos -> !level.isLoaded(pos));
    }

    /**
     * Takes the golem's claim out of the container into its pouch. The golem's load becomes what it took, and the record carries the same count, in the
     * same step. The claim is dropped: the golem arrived. Takes the claim's count at most, and no more than the pouch has room for, the production still
     * needs in storage, and the container holds beyond the stock target and the other productions' reservations.
     *
     * @return how many items were taken; zero if the claim is not for this container, the golem holds items or a load already, or nothing can be taken
     */
    public static int take(ServerLevel level, GolemEntity golem, CraftContainer container) {
        UUID id = golem.getUUID();
        Optional<Claim> claim = claimOf(id);
        if (claim.isEmpty() || golem.getLoad() != null || !golem.getPouch().isEmpty() || !claim.get().container().equals(container.pos())) {
            return 0;
        }

        dropClaim(id);
        Optional<Production> found = of(level, claim.get().order());
        if (found.isEmpty() || found.get().stage() != Production.Stage.COLLECTING) {
            return 0;
        }

        Production production = found.get();
        ItemStack kind = claim.get().item();
        int wanted = Math.min(claim.get().count(), golem.getPouch().room(kind));
        for (Amount left : inStorage(production)) {
            if (ItemStack.isSameItemSameComponents(left.item(), kind)) {
                wanted = Math.min(wanted, left.count());
            }
        }
        wanted = Math.min(wanted, takeableBy(level, container, kind, production.order()));
        if (wanted <= 0) {
            return 0;
        }

        int moved = 0;
        try (Transaction transaction = Transaction.openRoot()) {
            ResourceHandler<ItemResource> handler = container.handler();
            for (int slot = 0; slot < handler.size() && moved < wanted; slot++) {
                ItemResource resource = handler.getResource(slot);
                if (!resource.isEmpty() && ItemStack.isSameItemSameComponents(resource.toStack(), kind)) {
                    moved += handler.extract(slot, resource, Math.min(wanted - moved, handler.getAmountAsInt(slot)), transaction);
                }
            }
            transaction.commit();
        }
        if (moved <= 0) {
            return 0;
        }

        golem.getPouch().insert(kind.copyWithCount(moved));
        golem.setLoad(new ProductionLoad(production.order(), kind, moved));
        setCarry(level, production.order(), id, kind, moved);
        return moved;
    }

    /**
     * Puts the golem's load into the silo, as far as the silo has room, and collects it: the silo, the production's collected count and the record's
     * carried count change in one step. What the silo does not take stays on the golem, for the next silo.
     *
     * @return how many items went into the silo; zero if the silo is not the production's, is not owned by the order, or has no room
     */
    public static int deliver(ServerLevel level, GolemEntity golem, BlockPos silo) {
        ProductionLoad load = golem.getLoad();
        if (load == null) {
            return 0;
        }

        Optional<Production> found = of(level, load.order());
        if (found.isEmpty() || found.get().stage() != Production.Stage.COLLECTING || !found.get().silos().contains(silo)) {
            return 0;
        }

        Optional<SiloBlockEntity> target = siloAt(level, silo);
        if (target.isEmpty() || !target.get().owner().equals(Optional.of(load.order()))) {
            return 0;
        }

        int taken = target.get().insert(load.item(), load.count());
        if (taken <= 0) {
            return 0;
        }

        // The items are in the silo now: the pouch gives them up, so they are counted once
        golem.getPouch().removeKind(load.item(), taken);
        collect(level, load.order(), load.item(), taken);
        int left = load.count() - taken;
        setCarry(level, load.order(), golem.getUUID(), load.item(), left);
        golem.setLoad(left > 0 ? new ProductionLoad(load.order(), load.item(), left) : null);
        return taken;
    }

    /**
     * The golem's load becomes leftovers: its items stay in the pouch, and the record stops counting them, so the storage reserves them again. The pouch
     * goes back to the storage with the other leftovers, see ReturnLeftovers.
     */
    public static void returnAsLeftovers(ServerLevel level, GolemEntity golem) {
        ProductionLoad load = golem.getLoad();
        if (load == null) {
            return;
        }

        setCarry(level, load.order(), golem.getUUID(), load.item(), 0);
        golem.setLoad(null);
    }

    /**
     * Collects items of a kind into the production, as many as the plan still takes of the kind, up to the count. Counts only what the plan takes:
     * nothing above {@link Production#rawOf} is collected. Only a collecting production collects: from crafting on the silos are the truth.
     *
     * @return how many were collected
     */
    public static int collect(ServerLevel level, UUID order, ItemStack kind, int count) {
        Workshops data = Workshops.of(level);
        Optional<Production> found = data.production(order);
        if (found.isEmpty() || count <= 0 || kind.isEmpty() || found.get().stage() != Production.Stage.COLLECTING) {
            return 0;
        }

        Production production = found.get();
        int taken = Math.min(count, production.rawOf(kind) - production.collectedOf(kind));
        if (taken <= 0) {
            return 0;
        }

        List<Amount> collected = new ArrayList<>(production.collected());
        boolean merged = false;
        for (int index = 0; index < collected.size(); index++) {
            Amount made = collected.get(index);
            if (ItemStack.isSameItemSameComponents(made.item(), kind)) {
                collected.set(index, new Amount(made.item(), made.count() + taken));
                merged = true;
                break;
            }
        }
        if (!merged) {
            collected.add(new Amount(kind.copyWithCount(1), taken));
        }
        Production updated = production.withCollected(collected);
        // Everything collected: the silos hold the raw items, and the production crafts from them. Nothing crafts yet, see the crafting slice.
        boolean complete = outstanding(updated).stream().noneMatch(amount -> amount.count() > 0);
        data.putProduction(complete ? updated.withStage(Production.Stage.CRAFTING) : updated);
        return taken;
    }

    /**
     * The ticks of a second: how often each production is resolved, and how often a plan may be asked for an order, see {@link #ask}.
     */
    public static final int TICKS_PER_SECOND = 20;

    /**
     * A golem's claim on the raw items of a production: what it sets out to take from a container of the storage for a silo. It is in memory only: a
     * claim is dropped when the golem arrives, or dies, or is picked up, or changes its job, or unloads, when it expires, and when the server stops.
     *
     * @param order     the order of the production
     * @param item      the item with its components, a stack of one
     * @param count     how many the golem takes
     * @param container the container the golem takes them from
     * @param silo      the silo the golem brings them to
     * @param tick      the last game tick the golem made progress on the claim, see {@link #CLAIM_TICKS}
     */
    public record Claim(UUID order, ItemStack item, int count, BlockPos container, BlockPos silo, long tick) {
    }

    /**
     * How long a claim lasts without progress: thirty seconds. A golem that walks and works on its claim makes progress; one that does not gives it up.
     */
    public static final long CLAIM_TICKS = 30L * TICKS_PER_SECOND;

    /**
     * The claims of the golems, by golem. Cleared with the server, see {@link #forgetAll}.
     */
    private static final Map<UUID, Claim> CLAIMS = new HashMap<>();

    /**
     * @return whether the claim still holds at the tick: it made progress within {@link #CLAIM_TICKS}
     */
    private static boolean holds(Claim claim, long now) {
        return now - claim.tick() < CLAIM_TICKS;
    }

    /**
     * @return how many of the kind the production's storage still holds for it, beyond the claims of the other golems. A golem's own claim does not
     * count against it: the golem may replace its claim. Zero for an order without a production.
     */
    public static int claimable(ServerLevel level, UUID order, ItemStack kind, UUID golem) {
        Optional<Production> production = of(level, order);
        if (production.isEmpty()) {
            return 0;
        }

        int inStorage = 0;
        for (Amount amount : inStorage(production.get())) {
            if (ItemStack.isSameItemSameComponents(amount.item(), kind)) {
                inStorage += amount.count();
            }
        }

        long now = level.getGameTime();
        int claimed = 0;
        for (Map.Entry<UUID, Claim> entry : CLAIMS.entrySet()) {
            Claim claim = entry.getValue();
            if (!entry.getKey().equals(golem) && claim.order().equals(order) && holds(claim, now)
                    && ItemStack.isSameItemSameComponents(claim.item(), kind)) {
                claimed += claim.count();
            }
        }
        return Math.max(0, inStorage - claimed);
    }

    /**
     * Claims count items for the golem: it replaces the golem's claim, and is refused when the storage has not that many beyond the other claims.
     *
     * @return whether the claim was made
     */
    public static boolean claim(ServerLevel level, UUID golem, UUID order, ItemStack kind, int count, BlockPos container, BlockPos silo) {
        if (count <= 0 || kind.isEmpty() || count > claimable(level, order, kind, golem)) {
            return false;
        }

        CLAIMS.put(golem, new Claim(order, kind.copyWithCount(1), count, container.immutable(), silo.immutable(), level.getGameTime()));
        return true;
    }

    /**
     * @return the golem's claim, if it holds one that has not expired in the level's time
     */
    public static Optional<Claim> claimOf(UUID golem) {
        return Optional.ofNullable(CLAIMS.get(golem));
    }

    /**
     * Drops the golem's claim: it arrived, or it is gone.
     */
    public static void dropClaim(UUID golem) {
        CLAIMS.remove(golem);
    }

    /**
     * Counts progress on the golem's claim: its claim holds for {@link #CLAIM_TICKS} more ticks.
     */
    public static void progressClaim(ServerLevel level, UUID golem) {
        Claim claim = CLAIMS.get(golem);
        if (claim != null) {
            CLAIMS.put(golem, new Claim(claim.order(), claim.item(), claim.count(), claim.container(), claim.silo(), level.getGameTime()));
        }
    }

    /**
     * Drops the claims of the order: a production that stops collecting takes no more items, so its golems give up what they were to take.
     */
    private static void dropClaimsOf(UUID order) {
        CLAIMS.values().removeIf(claim -> claim.order().equals(order));
    }

    /**
     * Drops the claims that expired without progress, see {@link #CLAIM_TICKS}.
     */
    public static void expireClaims(ServerLevel level) {
        long now = level.getGameTime();
        CLAIMS.values().removeIf(claim -> !holds(claim, now));
    }

    /**
     * How long a golem that is not loaded is waited for: a minute. A golem that is back within it keeps its claim; one that is not is lost, see
     * {@link ProductionStall}.
     */
    public static final long ORPHAN_TICKS = 60L * TICKS_PER_SECOND;


    /**
     * Releases the golem from its production: its claim is dropped and its load becomes leftovers, in the pouch, which the storage takes back. This is
     * what leaving the production means for a golem: its death, a job change, and a stylus pickup, where the pouch goes with the golem.
     */
    public static void releaseGolem(ServerLevel level, GolemEntity golem) {
        dropClaim(golem.getUUID());
        returnAsLeftovers(level, golem);
    }

    /**
     * A load is only real while the record holds its entry: a load without one, as a save can leave it, becomes leftovers, so the record is the truth
     * about what a golem carries.
     */
    public static void reconcileLoad(ServerLevel level, GolemEntity golem) {
        ProductionLoad load = golem.getLoad();
        if (load == null) {
            return;
        }

        boolean recorded = of(level, load.order())
                .map(production -> production.carried().stream().anyMatch(carry -> carry.golem().equals(golem.getUUID())
                        && carry.count() == load.count() && ItemStack.isSameItemSameComponents(carry.item(), load.item())))
                .orElse(false);
        if (!recorded) {
            golem.setLoad(null);
        }
    }

    /**
     * The longest a refused answer is kept when nothing it depends on has changed. The contents of a storage do not bump its revision, so an answer that
     * depends on them (MISSING) expires by time: a few seconds.
     */
    public static final int ASK_KEPT_TICKS = 3 * TICKS_PER_SECOND;

    /**
     * A plan asked for an order: the tick it was asked at, what the answer depended on (see {@link #askState}), and what it said.
     */
    private record Asked(UUID workshop, long tick, AskState state, Result result) {
    }

    /**
     * What a refused answer depends on: the storage's revision (its links and members), the workshop's parts, settings and research, and its productions
     * (the places, the silos and their owners). Changes of the storage's contents, the claims and the recipes are not in it: they expire by time.
     */
    record AskState(long revision, List<WorkshopPart> parts, WorkshopSettings settings, int research, List<Production> productions) {
    }

    /**
     * The last answer of each order that did not start; see {@link #ask}. Kept in memory and cleared with the server, see {@link #forgetAll}.
     */
    private static final Map<UUID, Asked> ASKED = new HashMap<>();

    /**
     * @return what the answer of a plan for the workshop depends on, see {@link AskState}
     */
    static AskState askState(ServerLevel level, Workshop workshop) {
        long revision = workshop.storage().map(storage -> SharedStorages.of(level).revision(storage)).orElse(-1L);
        return new AskState(revision, workshop.parts(), workshop.settings(), workshop.research(), Workshops.of(level).productions());
    }

    /**
     * Asks whether the order can be started, as {@link #tryStart} does, but planning at most once a second per order. A refused answer is kept for a
     * second. After that it is asked again at once when what it depends on has changed (see {@link AskState}), and at the latest after
     * {@link #ASK_KEPT_TICKS}. A started production is not asked again.
     *
     * @return the answer, see {@link Result}
     */
    public static Result ask(ServerLevel level, Workshop workshop, Order order) {
        long now = level.getGameTime();
        AskState state = askState(level, workshop);
        Asked asked = ASKED.get(order.id());
        if (asked != null) {
            long age = now - asked.tick();
            boolean planned = age < TICKS_PER_SECOND;
            boolean unchanged = asked.state().equals(state) && age < ASK_KEPT_TICKS;
            if (planned || unchanged) {
                return asked.result();
            }
        }

        Result result = tryStart(level, workshop, order);
        if (result.start() == Start.STARTED) {
            ASKED.remove(order.id());
        } else {
            ASKED.put(order.id(), new Asked(workshop.id(), now, state, result));
        }
        return result;
    }

    /**
     * Forgets the answers kept for the orders, when the server stops: a server that starts again asks again. See {@link #ask}.
     */
    public static void forgetAll() {
        ASKED.clear();
        RESOLVED.clear();
        CLAIMS.clear();
        ProductionStall.forgetAll();
        MACHINE_CHECKS.clear();
        CHARGES.clear();
        UNMADE.clear();
        StockProductions.forgetAll();
    }

    /**
     * @return whether the production of the order is resolved at the tick: each order is due once in every {@link #TICKS_PER_SECOND} ticks, at its own
     * tick, so the resolving is spread over the second
     */
    public static boolean dueAt(UUID order, long gameTime) {
        return Math.floorMod(order.hashCode(), TICKS_PER_SECOND) == Math.floorMod(gameTime, TICKS_PER_SECOND);
    }

    /**
     * Resolves every production of the level, see {@link #resolve}.
     */
    public static void resolveAll(ServerLevel level) {
        for (Production production : List.copyOf(Workshops.of(level).productions())) {
            if (ownedBy(level, Workshops.of(level).get(production.workshop()))) {
                resolve(level, production);
            }
        }
        releaseOwnersWithoutProduction(level);
    }

    /**
     * Resolves the productions that are due at the level's tick, see {@link #dueAt}. A production is resolved by the level its workshop lives in only:
     * the saved data is the same for every level, see {@link #ownedBy}.
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        for (ServerLevel level : event.getServer().getAllLevels()) {
            long gameTime = level.getGameTime();
            for (Production production : List.copyOf(Workshops.of(level).productions())) {
                if (dueAt(production.order(), gameTime) && ownedBy(level, Workshops.of(level).get(production.workshop()))) {
                    resolve(level, production);
                }
            }
            if (gameTime % TICKS_PER_SECOND == 0) {
                releaseOwnersWithoutProduction(level);
                expireClaims(level);
                ProductionStall.check(level);
            }
        }
    }

    /**
     * Resolves one production. A production is left alone while its workshop's board or one of its silos is unloaded. A silo that is gone takes its
     * items with it, so the production drops the silo, and returns as a whole, see {@link #withoutLostSilos}. A production whose workshop or order is
     * gone ends, see {@link #end}. A returning production leaves once nothing is left in it, see {@link #finishReturn}.
     */
    static void resolve(ServerLevel level, Production production) {
        Workshops data = Workshops.of(level);
        Optional<Workshop> workshop = data.get(production.workshop());
        if (workshop.isPresent() && workshop.get().board().isPresent()
                && !level.isLoaded(workshop.get().board().get().pos())) {
            return;
        }
        if (production.silos().stream().anyMatch(pos -> !level.isLoaded(pos))) {
            return;
        }

        Production current = production;
        // A silo that is gone takes its items with it, and one that is unlinked keeps them: either way the production returns as a whole
        boolean lost = production.silos().stream().anyMatch(pos -> siloAt(level, pos).isEmpty() || !isSiloPart(workshop, pos));
        if (lost && production.stage() != Production.Stage.RETURNING) {
            current = production.withStage(Production.Stage.RETURNING).withWorkEnded();
            data.putProduction(current);
            dropClaimsOf(production.order());
        }
        if (production.silos().stream().anyMatch(pos -> siloAt(level, pos).isEmpty())) {
            current = withoutSilos(level, current, pos -> siloAt(level, pos).isEmpty());
            data.putProduction(current);
        }
        // A target that waits for a place ends with the wait: nothing waits in the silos, or the order needs no more (see ProductionFlow.waitsForPlace)
        if (current.stage() == Production.Stage.DELIVERING && current.working().isEmpty() && !ProductionFlow.waitsForPlace(level, current)) {
            current = current.withStage(Production.Stage.RETURNING);
            data.putProduction(current);
        }
        if (current.stage() == Production.Stage.CRAFTING && ProductionMachines.endIfLost(level, current)) {
            finishReturn(level, current.order());
            return;
        }
        boolean gone = workshop.isEmpty() || workshop.get().order(current.order()).isEmpty();
        // A stock production ends with its target, and gives its place to an order of a player, see StockProductions
        boolean over = !gone && (StockProductions.over(level, workshop.get(), current) || StockProductions.yields(level, workshop.get(), current));
        // Switched off: what runs gives its items back
        boolean off = !enabledFor(current.workshop()) && current.stage() != Production.Stage.RETURNING;
        if (gone || off || over || unmadeTooLong(level, workshop.get(), current)) {
            end(level, current.order());
        }
        finishReturn(level, current.order());
    }

    /**
     * The game time since which each crafting production has had a ready step that nothing in its workshop makes. In memory only.
     */
    private static final Map<UUID, Long> UNMADE = new HashMap<>();

    /**
     * Whether a step of the production is ready and has had no recipe in the workshop for {@link #ORPHAN_TICKS}: the tablet it was planned with is gone,
     * so the production would wait for good. An asleep workshop may hold the tablet where it is not loaded, so its productions wait. So does a
     * production a golem works on: the golem ends it itself, see CraftForProduction. The wait is as long as for a lost golem, since the golems of a
     * world that just loaded may not be there yet.
     */
    private static boolean unmadeTooLong(ServerLevel level, Workshop workshop, Production production) {
        boolean unmade = production.stage() == Production.Stage.CRAFTING && production.working().isEmpty()
                && ProductionCrafts.readySteps(production).stream()
                .anyMatch(step -> ProductionCrafts.freeCraft(production, step) >= 0
                        && WorkshopProductions.picksOf(level, workshop, production.plan().steps().get(step)).isEmpty())
                && !WorkshopSleep.asleep(level, workshop);
        if (!unmade) {
            UNMADE.remove(production.order());
            return false;
        }
        long now = level.getGameTime();
        long since = UNMADE.computeIfAbsent(production.order(), found -> now);
        if (now - since < ORPHAN_TICKS) {
            return false;
        }
        UNMADE.remove(production.order());
        return true;
    }

    /**
     * @return whether the position is a silo part of the workshop, linked to it
     */
    private static boolean isSiloPart(Optional<Workshop> workshop, BlockPos pos) {
        return workshop.isPresent() && workshop.get().parts().stream().anyMatch(part -> part.kind() == PartKind.SILO && part.pos().equals(pos));
    }

    /**
     * The production without the silos that are gone. Its collected count follows the silos that are left: what a gone silo held left with it, see
     * {@link #siloRemoved}, and it is no longer collected.
     *
     * @param gone whether a silo of the production is gone
     * @return the production with the silos that are not gone, and the collected items those hold
     */
    private static Production withoutSilos(ServerLevel level, Production production, Predicate<BlockPos> gone) {
        List<BlockPos> kept = production.silos().stream().filter(pos -> !gone.test(pos)).toList();
        // Only a collecting production counts what its silos hold: from crafting on the silos are the truth, and the record keeps no collected count
        List<Amount> held = new ArrayList<>();
        if (production.stage() == Production.Stage.COLLECTING) {
            for (Amount raw : production.plan().raw()) {
                int count = 0;
                for (BlockPos pos : kept) {
                    count += siloAt(level, pos).map(silo -> silo.count(raw.item())).orElse(0);
                }
                if (count > 0) {
                    held.add(new Amount(raw.item().copyWithCount(1), count));
                }
            }
        }
        return production.withSilos(kept).withCollected(held);
    }

    /**
     * A silo is broken: its items drop with it, see {@link SiloBlockEntity#preRemoveSideEffects}. The production that owns it drops the silo at once,
     * so the record never counts items that are gone: the production returns as a whole, and ends when nothing is left, see {@link #finishReturn}.
     * Called while the silo's block entity still stands, so the silo at the position is left out explicitly.
     */
    public static void siloRemoved(ServerLevel level, BlockPos pos) {
        Workshops data = Workshops.of(level);
        for (Production production : List.copyOf(data.productions())) {
            if (!production.silos().contains(pos)) {
                continue;
            }
            Production current = withoutSilos(level, production, gone -> gone.equals(pos) || siloAt(level, gone).isEmpty())
                    .withStage(Production.Stage.RETURNING).withWorkEnded();
            data.putProduction(current);
            dropClaimsOf(current.order());
            finishReturn(level, current.order());
        }
    }

    /**
     * Removes a returning production that holds nothing any more: no item in its silos, and nothing carried for it. Its silos are released, and its
     * carries are with its golems, who return them as leftovers. Other stages are left alone.
     */
    static void finishReturn(ServerLevel level, UUID order) {
        Workshops data = Workshops.of(level);
        Optional<Production> found = data.production(order);
        if (found.isEmpty() || found.get().stage() != Production.Stage.RETURNING) {
            return;
        }

        Production production = found.get();
        if (!production.collected().isEmpty() || !production.carried().isEmpty() || holdsItems(level, production)) {
            return;
        }
        release(level, production);
        remove(level, data, production);
    }

    /**
     * @return the productions of the workshop that are returning, in the order of the workshop's orders, and the ones whose order is gone last
     */
    public static List<Production> returningFor(ServerLevel level, Workshop workshop) {
        List<Production> found = new ArrayList<>();
        if (!ownedBy(level, Optional.of(workshop))) {
            return found;
        }
        for (Production production : Workshops.of(level).productions()) {
            if (production.workshop().equals(workshop.id()) && production.stage() == Production.Stage.RETURNING) {
                found.add(production);
            }
        }
        return found;
    }

    /**
     * Takes what a golem can carry out of a silo of a returning production, into its pouch: as many items of the first kind the storage has room for,
     * up to the pouch's room. The items leave the silo and the production's collected count with them, so nothing stays reserved or counted as
     * collected; the pouch's items are leftovers, which the storage takes back, see {@link ReturnLeftovers}.
     *
     * @param containers the containers the golem's storage links, see {@link CraftPlanning#linked}
     * @return how many items went into the pouch; zero if the silo is not of a returning production, is empty, or no kind fits
     */
    public static int returnFromSilo(ServerLevel level, GolemEntity golem, BlockPos pos, List<CraftContainer> containers) {
        Optional<SiloBlockEntity> silo = siloAt(level, pos);
        if (silo.isEmpty() || silo.get().owner().isEmpty()) {
            return 0;
        }

        Optional<Production> found = Workshops.of(level).production(silo.get().owner().get());
        if (found.isEmpty() || found.get().stage() != Production.Stage.RETURNING) {
            return 0;
        }

        for (SiloContents.Entry entry : silo.get().entries()) {
            int count = Math.min(entry.count(), golem.getPouch().room(entry.item()));
            if (count <= 0 || CraftPlanning.bestReturnTier(level, containers, entry.item().copyWithCount(count)) == CraftPlanning.NO_TIER) {
                continue;
            }

            int taken = silo.get().extract(entry.item(), count);
            if (taken <= 0) {
                continue;
            }
            golem.getPouch().insert(entry.item().copyWithCount(taken));
            finishReturn(level, found.get().order());
            return taken;
        }
        return 0;
    }

    /**
     * @return whether the silo at the position belongs to a returning production, and holds an item that the storage has room for and the golem's pouch
     * takes: the check of {@link #returnFromSilo}, without moving anything
     */
    public static boolean returnableFrom(ServerLevel level, GolemEntity golem, BlockPos pos, List<CraftContainer> containers) {
        Optional<SiloBlockEntity> silo = siloAt(level, pos);
        if (silo.isEmpty() || silo.get().owner().isEmpty()) {
            return false;
        }

        Optional<Production> found = Workshops.of(level).production(silo.get().owner().get());
        if (found.isEmpty() || found.get().stage() != Production.Stage.RETURNING) {
            return false;
        }

        for (SiloContents.Entry entry : silo.get().entries()) {
            int count = Math.min(entry.count(), golem.getPouch().room(entry.item()));
            if (count > 0 && CraftPlanning.bestReturnTier(level, containers, entry.item().copyWithCount(count)) != CraftPlanning.NO_TIER) {
                return true;
            }
        }
        return false;
    }

    /**
     * How many items the storage cannot take for a returning production: what its silos hold of the kinds that no linked container has room for.
     * Zero for a production with nothing in its silos.
     */
    public static int heldUnstored(ServerLevel level, Workshop workshop, List<CraftContainer> containers) {
        int held = 0;
        for (Production production : returningFor(level, workshop)) {
            for (BlockPos pos : production.silos()) {
                Optional<SiloBlockEntity> silo = siloAt(level, pos);
                if (silo.isEmpty() || silo.get().owner().isEmpty()) {
                    continue;
                }
                for (SiloContents.Entry entry : silo.get().entries()) {
                    if (CraftPlanning.bestReturnTier(level, containers, entry.item().copyWithCount(1)) == CraftPlanning.NO_TIER) {
                        held += entry.count();
                    }
                }
            }
        }
        return held;
    }

    /**
     * @return how many items of a returning production its silos hold that no linked container of its storage has room for
     */
    public static int heldUnstoredOf(ServerLevel level, Production production) {
        List<CraftContainer> containers = containersOf(level, production);
        int held = 0;
        for (BlockPos pos : production.silos()) {
            Optional<SiloBlockEntity> silo = siloAt(level, pos);
            if (silo.isEmpty()) {
                continue;
            }
            for (SiloContents.Entry entry : silo.get().entries()) {
                if (CraftPlanning.bestReturnTier(level, containers, entry.item().copyWithCount(1)) == CraftPlanning.NO_TIER) {
                    held += entry.count();
                }
            }
        }
        return held;
    }

    /**
     * Clears the owner of each loaded silo whose owner has no production: a silo is owned only by the production that started it.
     */
    private static void releaseOwnersWithoutProduction(ServerLevel level) {
        for (Workshop workshop : Workshops.of(level).all()) {
            if (!ownedBy(level, Optional.of(workshop))) {
                continue;
            }
            for (WorkshopPart part : workshop.parts()) {
                if (part.kind() != PartKind.SILO) {
                    continue;
                }
                Optional<SiloBlockEntity> silo = siloAt(level, part.pos());
                if (silo.isPresent() && silo.get().owner().isPresent() && Workshops.of(level).production(silo.get().owner().get()).isEmpty()) {
                    silo.get().setOwner(Optional.empty());
                }
            }
        }
    }

    /**
     * Ends the production of the order. A production that collected nothing and whose silos are empty leaves, and its silos are released. One that
     * holds items goes to {@link Production.Stage#RETURNING} and keeps its silos: the items wait there to go back to the storage.
     */
    public static void end(ServerLevel level, UUID order) {
        Workshops data = Workshops.of(level);
        Optional<Production> found = data.production(order);
        if (found.isEmpty()) {
            return;
        }

        Production production = found.get();
        // A production that ends takes its claims with it: nothing is to be taken for it any more
        dropClaimsOf(order);
        // The silos are in the workshop's dimension, which need not be the one of the golem or player that ends the production
        ServerLevel own = data.get(production.workshop()).map(workshop -> ownLevelOf(level, workshop)).orElse(level);
        if (!production.collected().isEmpty() || holdsItems(own, production)) {
            data.putProduction(production.withStage(Production.Stage.RETURNING).withWorkEnded());
            return;
        }

        release(own, production);
        remove(own, data, production);
    }

    /**
     * Ends every production of a workshop that is dissolved. There is no workshop left to return the items, so the productions are removed at once, and
     * their silos are released with the items in them: an orphan silo keeps its items, see {@link #siloAt}.
     */
    public static void dissolveOf(ServerLevel level, UUID workshop) {
        Workshops data = Workshops.of(level);
        for (Production production : List.copyOf(data.productions())) {
            if (!production.workshop().equals(workshop)) {
                continue;
            }
            dropClaimsOf(production.order());
            for (BlockPos pos : production.silos()) {
                Optional<SiloBlockEntity> silo = siloAt(level, pos);
                if (silo.isPresent() && silo.get().owner().equals(Optional.of(production.order()))) {
                    silo.get().setOwner(Optional.empty());
                }
            }
            remove(level, data, production);
        }
    }

    /**
     * Removes the production, and the hidden stock order with it when the production made one: a stock order never stays without its production.
     */
    private static void remove(ServerLevel level, Workshops data, Production production) {
        data.removeProduction(production.order());
        data.get(production.workshop())
                .flatMap(Workshop::stock)
                .filter(stock -> stock.order().id().equals(production.order()))
                .ifPresent(stock -> {
                    data.update(production.workshop(), workshop -> workshop.withStock(Optional.empty()));
                    StockProductions.ended(level, production.workshop(), stock);
                });
    }

    /**
     * Releases the loaded silos the production owns, if they are empty: their owner is cleared. A silo with items, or an unloaded silo, keeps its owner.
     */
    static void release(ServerLevel level, Production production) {
        for (BlockPos pos : production.silos()) {
            Optional<SiloBlockEntity> silo = siloAt(level, pos);
            if (silo.isPresent() && silo.get().owner().equals(Optional.of(production.order())) && silo.get().used() == 0) {
                silo.get().setOwner(Optional.empty());
            }
        }
    }

    /**
     * @return whether a silo of the production holds items, or may hold them as it is not loaded, so the production cannot just leave
     */
    static boolean holdsItems(ServerLevel level, Production production) {
        if (hasUnloadedSilo(level, production)) {
            return true;
        }
        for (BlockPos pos : production.silos()) {
            Optional<SiloBlockEntity> silo = siloAt(level, pos);
            if (silo.isPresent() && silo.get().used() > 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return the silo at the position, if its chunk is loaded and a silo block entity is there
     */
    static Optional<SiloBlockEntity> siloAt(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof SiloBlockEntity silo)) {
            return Optional.empty();
        }
        return Optional.of(silo);
    }
}
