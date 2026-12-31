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
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Cell;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Method;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionLimits;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlan;
import com.klikli_dev.principiamagica.content.golem.workshop.production.ProductionPlanner;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveContents;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveVessel;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWall;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWalls;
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
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * The operations on the productions: the only place that changes them. A production is saved in {@link Workshops}, one per order, and its archives are
 * owned by its order while it lasts. Every change keeps the rules of {@link Production#problem()}.
 * <p>
 * The reserved items are never stored separately: they are the plan's raw items minus the per-kind fetched ledger of each production, see
 * {@link #inStorage(Production)} and {@link #reservedAt}.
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
     * after {@link #enableFor}. A production of such a workshop without it waits without crafting. Transient, and only the gametests set it.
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
     * The plan depth of a workshop without a scribal orrery: the steps beyond it are not planned, see {@link ProductionPlanner}.
     */
    public static final int DEPTH = ProductionCapacity.BASE_DEPTH;

    /**
     * Gives one workshop another plan depth, for the gametests, see {@link ProductionCapacity#depthFor}.
     */
    public static void depthFor(UUID workshop, int depth) {
        ProductionCapacity.depthFor(workshop, depth);
    }

    /**
     * @return the plan depth of the workshop's productions, from the planning capacity seam {@link ProductionCapacity#of}
     */
    public static int depthOf(ServerLevel level, Workshop workshop) {
        return ProductionCapacity.of(level, workshop).depth();
    }

    /**
     * What the start of a production said, in the order the checks run, see {@link #tryStart}.
     */
    public enum Start {
        /** The feature is off for the workshop: nothing is planned or changed. */
        DISABLED,
        /**
         * The workshop has no loaded archive, no live storage, or no loaded golem to plan with; or the plan has a craft step and there is no loaded work
         * mat.
         */
        NO_PARTS,
        /** The plan is complete, and the workshop lost its archive, see {@link #archiveMissing}. */
        NO_ARCHIVE,
        /** Every place of the workshop is taken by a crafting or delivering production, see {@link #placesOf} and {@link #activeIn}. */
        NO_PLACE,
        /** Crafting in one step covers the whole free amount: the golems craft the order as they do without a production. */
        NOT_NEEDED,
        /** The order has golem claims or machine batches running: the production starts once they are done. */
        BUSY,
        /** Some items are neither in the storage nor craftable within the depth: the plan names them. */
        MISSING,
        /** The plan is beyond the bounds of the planner. */
        TOO_LARGE,
        /** The archives of the workshop do not hold the plan's space: the result says how much is needed and how much is free. */
        NO_ARCHIVE_SPACE,
        /** The production is saved and its archives are owned by the order. */
        STARTED
    }

    /**
     * The result of {@link #tryStart}.
     *
     * @param start  the reason, see {@link Start}
     * @param needed the archive slots the plan needs, for a plan that was made; zero otherwise
     * @param free   the free archive slots of the workshop's archives, for {@link Start#NO_ARCHIVE_SPACE}; zero otherwise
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
     * A formed archive wall with free slates: its index position and the slate positions that no order owns and that hold no items.
     * The slates of one wall act as one merged vessel.
     *
     * @param index      the index position of the wall
     * @param freeSlates the free slates of the wall, in the wall's deterministic order
     */
    public record WallSpace(BlockPos index, List<BlockPos> freeSlates) {

        public WallSpace {
            index = index.immutable();
            freeSlates = List.copyOf(freeSlates);
        }

        /**
         * @return how many slots the free slates hold together
         */
        public int freeSlots() {
            return this.freeSlates.size() * ArchiveSlateBlockEntity.SLOTS;
        }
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

        Optional<List<Method>> every = WorkshopProductions.methodsWithEveryMachine(level, workshop);
        boolean needed = false;
        if (!workshop.links().isEmpty() && every.isPresent()) {
            List<ContainerLink> links = workshop.links();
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
        List<ContainerLink> links = Workshops.of(level).links(production.workshop());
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
     * The in-memory caches of the reservations and planning asks keep at most this many entries, evicting the least recently used.
     */
    public static final int MAX_CACHE_ENTRIES = 256;

    private static <K, V> Map<K, V> boundedCache() {
        return new LinkedHashMap<>(16, 0.75f, true) {
            @Override
            protected boolean removeEldestEntry(Map.Entry<K, V> eldest) {
                return this.size() > MAX_CACHE_ENTRIES;
            }
        };
    }

    private record ResolvedKey(ResourceKey<Level> dimension, UUID workshop) {
    }

    /**
     * The containers of each storage and dimension, resolved for the tick, see {@link #linkedContainers}. Cleared with the server, see
     * {@link #forgetAll}.
     */
    private static final Map<ResolvedKey, Resolved> RESOLVED = boundedCache();

    /**
     * @return the linked containers of the storage in the order of its links, see {@link Resolved}: built with a {@link StorageIndex} once per tick
     */
    public static List<CraftContainer> linkedContainers(ServerLevel level, GolemEntity golem) {
        Optional<UUID> workshop = golem.workshop();
        if (workshop.isPresent()) {
            return linkedContainers(level, workshop.get());
        }
        return golem.getWorkplace(level).map(workplace -> CraftPlanning.linked(level, workplace)).orElse(List.of());
    }

    static List<CraftContainer> linkedContainers(ServerLevel level, UUID workshop) {
        long tick = level.getGameTime();
        long revision = Workshops.of(level).revision(workshop);
        ResolvedKey key = new ResolvedKey(level.dimension(), workshop);
        Resolved resolved = RESOLVED.get(key);
        if (resolved != null && resolved.tick() == tick && resolved.revision() == revision) {
            return resolved.containers();
        }

        List<ContainerLink> links = Workshops.of(level).links(workshop);
        List<CraftContainer> containers = new StorageIndex(level, Workplace.EMPTY.withLinks(links)).linked();
        RESOLVED.put(key, new Resolved(tick, revision, containers));
        INDEXES.merge(workshop, 1, Integer::sum);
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
     * How many of the kind the container holds are reserved for the active productions of its storage. The reserved amount of the kind
     * is charged to its containers in the order of its links: each takes what it holds, up to what is left. Players can still take the items; only the
     * golems' availability (see {@link CraftPlanning#takeable} and {@link CraftPlanning#surplus}) is reduced by this amount.
     *
     * @return the reserved count in this container; zero when no active production holds the container's storage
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
     * @return how many of the kind the productions reserve in the container, except the production of the order, see
     * {@link #reservedAt(ServerLevel, CraftContainer, ItemStack)}
     */
    private static int reservedAt(ServerLevel level, BlockPos key, ItemStack kind, Optional<UUID> except) {
        // Only the productions of this level's workshops, in a storage of this level's dimension: the same position in another dimension is another chest
        List<Production> active = Workshops.of(level).productions().stream()
                .filter(production -> production.stage() != Production.Stage.RETURNING)
                .filter(production -> except.map(order -> !production.order().equals(order)).orElse(true))
                .filter(production -> ownedBy(level, Workshops.of(level).get(production.workshop())))
                .filter(production -> Workshops.of(level).get(production.workshop())
                        .flatMap(Workshop::board)
                        .map(board -> board.dimension().equals(level.dimension()))
                        .orElse(false))
                .toList();
        if (active.isEmpty()) {
            return 0;
        }

        int reserved = 0;
        for (UUID workshop : active.stream().map(Production::workshop).distinct().toList()) {
            // Raw materials come from the supply containers only, so only they are charged
            List<CraftContainer> ordered = linkedContainers(level, workshop).stream().filter(CraftContainer::supply).toList();
            if (ordered.stream().anyMatch(found -> found.key().equals(key))) {
                reserved += chargesOf(level, workshop, ordered, active, kind, except).getOrDefault(key, 0);
            }
        }
        return reserved;
    }

    /**
     * What the reservations of one kind charge to each container of a storage, the counts of the kind each container held when that was summed, and
     * the state of the productions and the tick it was summed in. The held counts let a container change within the tick invalidate the charges.
     */
    private record Charges(long tick, int revision, Map<BlockPos, Integer> holding, Map<BlockPos, Integer> byContainer) {
        private boolean sameHolding(List<CraftContainer> ordered, ItemStack kind) {
            if (this.holding.size() != ordered.size()) {
                return false;
            }
            for (CraftContainer found : ordered) {
                if (this.holding.getOrDefault(found.key(), -1) != countExact(found.handler(), kind)) {
                    return false;
                }
            }
            return true;
        }
    }

    private record ChargesKey(ResourceKey<Level> dimension, UUID storage, ItemResource kind, Optional<UUID> except) {
    }

    private static final Map<ChargesKey, Charges> CHARGES = boundedCache();

    /**
     * The charges of {@link #reservedAt} for every container of the storage, summed once in a tick and again after a production or a container's
     * contents changed.
     */
    private static Map<BlockPos, Integer> chargesOf(ServerLevel level, UUID storage, List<CraftContainer> ordered, List<Production> active,
                                                    ItemStack kind, Optional<UUID> except) {
        ChargesKey key = new ChargesKey(level.dimension(), storage, ItemResource.of(kind), except);
        long tick = level.getGameTime();
        int revision = Workshops.of(level).productionRevision();
        Charges kept = CHARGES.get(key);
        if (kept != null && kept.tick() == tick && kept.revision() == revision && kept.sameHolding(ordered, kind)) {
            return kept.byContainer();
        }

        TickCost.count(TickCost.Work.RESERVATION_SUM, storage);
        int remaining = 0;
        for (Production production : active) {
            if (production.workshop().equals(storage)) {
                for (Amount amount : inStorage(production)) {
                    if (ItemStack.isSameItemSameComponents(amount.item(), kind)) {
                        remaining += amount.count();
                    }
                }
            }
        }

        Map<BlockPos, Integer> holding = new HashMap<>();
        for (CraftContainer found : ordered) {
            holding.put(found.key(), countExact(found.handler(), kind));
        }
        Map<BlockPos, Integer> charges = new HashMap<>();
        for (CraftContainer found : ordered) {
            if (remaining <= 0) {
                break;
            }
            int charge = Math.min(remaining, holding.getOrDefault(found.key(), 0));
            charges.put(found.key(), charge);
            remaining -= charge;
        }
        CHARGES.put(key, new Charges(tick, revision, holding, charges));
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
     * How many places the workshop has, from the planning capacity seam {@link ProductionCapacity#of}: one without a scribal orrery, and one for each
     * loaded desk beyond that. An active production takes a place.
     */
    public static int placesOf(ServerLevel level, Workshop workshop) {
        return ProductionCapacity.of(level, workshop).places();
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
     * result: the feature is on for the workshop; the order has no production yet; the workshop has a loaded archive, a live storage and a loaded golem to
     * plan with; a place is free; no golem covers the whole free amount in one step; the order has no claims or batches running; the plan from the
     * tablets of all golems and shelves (see {@link WorkshopProductions#methodsOf(ServerLevel, Workshop)}), {@link #depthOf} steps deep, is complete; a
     * plan with a craft step has a loaded work mat, which machine steps do not need; and the archives have the plan's space, chosen by
     * {@link #chooseArchives}.
     * <p>
     * A start changes the archives (owned by the order) and saves the production, crafting. Nothing else changes; raws stay in storage and remain
     * reserved there until golems fetch them.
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
     * What {@link #tryStart} would say for the order once the given production were gone and had given back what it holds: its place, its archives and
     * the items it reserved or fetched would be free. Nothing is started or changed.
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

        List<ArchiveWall> walls = loadedWalls(level, workshop);
        List<GolemEntity> golems = OrderAccounting.craftingGolems(level, workshop);
        // A workshop that lost its archive still plans, so its order can tell that apart from missing items
        boolean noArchive = walls.isEmpty() && archiveMissing(level, workshop);
        if (workshop.links().isEmpty() || (walls.isEmpty() && !noArchive) || golems.isEmpty()) {
            return Result.of(Start.NO_PARTS);
        }

        int taken = activeIn(level, workshop.id()) - (gone.isPresent() ? 1 : 0);
        // The archive comes before a place: without one a free place changes nothing
        if (!noArchive && (taken >= placesOf(level, workshop) || (gone.isEmpty() && !Workshops.of(level).hasRoomForProduction()))) {
            return Result.of(Start.NO_PLACE);
        }

        List<ItemStack> stock = new ArrayList<>(stockOf(level, workshop.id(), order.result()));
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
            // Without an archive a plan that is too large would not be possible with one either: nothing to say about the archive
            return Result.of(noArchive ? Start.NO_PARTS : Start.TOO_LARGE);
        }
        // The archive is named before a mat, in the order a player fixes them
        if (noArchive) {
            return Result.of(Start.NO_ARCHIVE);
        }
        if (plan.steps().stream().anyMatch(step -> !step.machine())
                && workshop.parts().stream().noneMatch(part -> part.kind() == PartKind.MAT && level.isLoaded(part.pos()))) {
            return Result.of(Start.NO_PARTS);
        }

        List<WallSpace> spaces = freeSpaces(level, walls);
        if (gone.isPresent()) {
            spaces = withGoneSlates(level, spaces, gone.get());
        }
        int free = spaces.stream().mapToInt(WallSpace::freeSlots).sum();
        Optional<List<BlockPos>> chosen = chooseSlates(spaces, plan.slots(), plan.producedKinds());
        if (chosen.isEmpty()) {
            return new Result(Start.NO_ARCHIVE_SPACE, plan.slots(), free);
        }
        if (gone.isPresent()) {
            return new Result(Start.STARTED, plan.slots(), free);
        }

        for (BlockPos pos : chosen.get()) {
            slateAt(level, pos).orElseThrow().setOwner(Optional.of(order.id()));
        }
        Workshops data = Workshops.of(level);
        data.putProduction(new Production(order.id(), workshop.id(), workshop.id(), plan, Production.Stage.CRAFTING, chosen.get(), List.of(), List.of(), List.of(), List.of()));
        data.wake(workshop.id());
        return new Result(Start.STARTED, plan.slots(), free);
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
     * Why the last ask started no production for the order, as the order's state, see {@link #ask}. A workshop without a loaded archive says only that it
     * lost its archive, see {@link #archiveMissing}: else its orders are as they were without productions.
     */
    static Optional<OrderAccounting.State> refusalOf(ServerLevel level, Workshop workshop, Order order) {
        Asked asked = ASKED.get(order.id());
        if (asked == null || !enabledFor(workshop.id())) {
            return Optional.empty();
        }
        return switch (asked.result().start()) {
            // With a loaded archive, only a plan with a craft step and no mat lacks parts
            case NO_PARTS -> !loadedWalls(level, workshop).isEmpty()
                    && workshop.parts().stream().noneMatch(part -> part.kind() == PartKind.MAT && level.isLoaded(part.pos()))
                    ? Optional.of(OrderAccounting.State.NEEDS_MAT) : Optional.empty();
            case NO_ARCHIVE -> archiveMissing(level, workshop) ? Optional.of(OrderAccounting.State.NEEDS_ARCHIVE) : Optional.empty();
            case NO_PLACE -> Optional.of(OrderAccounting.State.WAITING_PLACE);
            case NO_ARCHIVE_SPACE -> Optional.of(OrderAccounting.State.WAITING_ARCHIVE_SPACE);
            case TOO_LARGE -> Optional.of(OrderAccounting.State.PLAN_TOO_LARGE);
            default -> Optional.empty();
        };
    }

    /**
     * Whether the workshop lost its archive: it had one linked, and no linked archive wall forms any more. A linked index that is not loaded may
     * stand, so it is not missing. A workshop that never linked an archive misses none.
     */
    private static boolean archiveMissing(ServerLevel level, Workshop workshop) {
        return workshop.hadArchive() && workshop.parts().stream()
                .filter(part -> part.kind() == PartKind.ARCHIVE)
                .noneMatch(part -> !level.isLoaded(part.pos()) || ArchiveWalls.wallAtIndex(level, part.pos()).isPresent());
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
    static List<ItemStack> stockOf(ServerLevel level, UUID workshop, ItemStack item) {
        List<ContainerLink> links = Workshops.of(level).links(workshop);
        return CraftPlanner.pool(new StorageIndex(level, Workplace.EMPTY.withLinks(links)).surplus(), item);
    }

    /**
     * @return the free slates of each formed archive wall a production may take: the empty slates that no order owns. A slate that still holds
     * items of another order is not chosen until it is empty.
     */
    static List<WallSpace> freeSpaces(ServerLevel level, List<ArchiveWall> walls) {
        List<WallSpace> spaces = new ArrayList<>();
        for (ArchiveWall wall : walls) {
            List<BlockPos> free = ArchiveWalls.freeSlates(level, wall);
            if (!free.isEmpty()) {
                spaces.add(new WallSpace(wall.index(), free));
            }
        }
        return spaces;
    }

    /**
     * Adds the slates of a production that would be gone back as free slates for {@link #wouldStart}, so a stock production can see whether an
     * order would start without it.
     */
    private static List<WallSpace> withGoneSlates(ServerLevel level, List<WallSpace> spaces, Production gone) {
        Map<BlockPos, List<BlockPos>> byWall = new LinkedHashMap<>();
        for (WallSpace space : spaces) {
            byWall.put(space.index(), new ArrayList<>(space.freeSlates()));
        }
        for (BlockPos pos : gone.slates()) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            Optional<ArchiveWall> found = ArchiveWalls.formedWall(level, pos);
            if (found.isEmpty()) {
                continue;
            }
            ArchiveWall wall = found.get();
            List<BlockPos> list = byWall.get(wall.index());
            if (list == null) {
                list = new ArrayList<>(ArchiveWalls.freeSlates(level, wall));
                byWall.put(wall.index(), list);
            }
            if (!list.contains(pos)) {
                list.add(pos);
            }
        }
        List<WallSpace> updated = new ArrayList<>();
        for (Map.Entry<BlockPos, List<BlockPos>> entry : byWall.entrySet()) {
            updated.add(new WallSpace(entry.getKey(), entry.getValue()));
        }
        return updated;
    }

    /**
     * The slates to claim for a plan that needs the given slots. A single wall is preferred: the wall with the least free space that holds the
     * plan, claiming only the blocks needed (the slates of one wall act as one merged vessel, so no fragmentation allowance is needed there).
     * Otherwise the fewest blocks across several walls are claimed, largest walls first; fragmentation is allowed for per additional wall:
     * when m walls are claimed, up to one extra slot per produced kind per additional wall is added to the requirement, never per block.
     * Among equals the lower position comes first.
     *
     * @param spaces the free walls with their free slates
     * @param needed the base slots the plan needs
     * @param kinds  how many distinct produced kinds the plan has, the fragmentation allowance per additional wall
     * @return the slate positions to own, in the order of the choice; empty when nothing is needed; and empty again when the spaces are too small
     */
    public static Optional<List<BlockPos>> chooseSlates(List<WallSpace> spaces, int needed, int kinds) {
        if (needed <= 0) {
            return Optional.of(List.of());
        }
        int slotsPerSlate = ArchiveSlateBlockEntity.SLOTS;

        List<WallSpace> usable = spaces.stream().filter(space -> !space.freeSlates().isEmpty()).toList();
        Optional<WallSpace> single = usable.stream().filter(space -> space.freeSlots() >= needed)
                .min(Comparator.comparingInt(WallSpace::freeSlots).thenComparing(WallSpace::index, Productions::byPosition));
        if (single.isPresent()) {
            int blocks = (needed + slotsPerSlate - 1) / slotsPerSlate;
            return Optional.of(List.copyOf(single.get().freeSlates().subList(0, blocks)));
        }

        List<WallSpace> largest = usable.stream()
                .sorted(Comparator.comparingInt(WallSpace::freeSlots).reversed()
                        .thenComparing(WallSpace::index, Productions::byPosition))
                .toList();
        for (int walls = 2; walls <= largest.size(); walls++) {
            long allowed = needed + (long) (walls - 1) * Math.max(0, kinds);
            long blocks = (allowed + slotsPerSlate - 1) / slotsPerSlate;
            long capacity = 0;
            for (int index = 0; index < walls; index++) {
                capacity += largest.get(index).freeSlates().size();
            }
            if (capacity < blocks || blocks < walls) {
                continue;
            }
            List<BlockPos> chosen = new ArrayList<>();
            long remaining = blocks;
            for (int index = 0; index < walls && remaining > 0; index++) {
                WallSpace space = largest.get(index);
                int take = (int) Math.min(remaining, space.freeSlates().size());
                chosen.addAll(space.freeSlates().subList(0, take));
                remaining -= take;
            }
            if (remaining == 0) {
                return Optional.of(List.copyOf(chosen));
            }
        }
        return Optional.empty();
    }

    private static int byPosition(BlockPos a, BlockPos b) {
        return Comparator.comparingInt((BlockPos pos) -> pos.getX())
                .thenComparingInt(pos -> pos.getY())
                .thenComparingInt(pos -> pos.getZ())
                .compare(a, b);
    }

    /**
     * The formed archive walls linked to the workshop that are loaded and valid, in the order the workshop links them.
     */
    static List<ArchiveWall> loadedWalls(ServerLevel level, Workshop workshop) {
        List<ArchiveWall> walls = new ArrayList<>();
        for (WorkshopPart part : workshop.parts()) {
            if (part.kind() != PartKind.ARCHIVE || !level.isLoaded(part.pos())) {
                continue;
            }
            Optional<ArchiveWall> wall = ArchiveWalls.wallAtIndex(level, part.pos());
            if (wall.isPresent() && ArchiveWalls.availability(level, wall.get()) == ArchiveWalls.Availability.VALID) {
                walls.add(wall.get());
            }
        }
        return walls;
    }

    /**
     * @return the distinct formed walls the production owns slates in, that are loaded and valid, in deterministic order
     */
    public static List<ArchiveWall> ownedWalls(ServerLevel level, Production production) {
        Map<BlockPos, ArchiveWall> walls = new LinkedHashMap<>();
        for (BlockPos pos : production.slates()) {
            if (!level.isLoaded(pos)) {
                continue;
            }
            Optional<ArchiveWall> wall = ArchiveWalls.formedWall(level, pos);
            if (wall.isPresent() && ArchiveWalls.availability(level, wall.get()) == ArchiveWalls.Availability.VALID) {
                walls.putIfAbsent(wall.get().index(), wall.get());
            }
        }
        List<ArchiveWall> result = new ArrayList<>(walls.values());
        result.sort(Comparator.comparing(ArchiveWall::index));
        return List.copyOf(result);
    }

    /**
     * @return how many productions of the workshop hold a place: the crafting and delivering ones, each takes one of its places. A returning
     * production holds none: its items only wait to go back to the storage
     */
    public static int activeIn(ServerLevel level, UUID workshop) {
        return (int) Workshops.of(level).productions().stream()
                .filter(production -> production.workshop().equals(workshop)
                        && (production.stage() == Production.Stage.CRAFTING || production.stage() == Production.Stage.DELIVERING))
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
     * @return how many raws the production has fetched so far, all kinds together
     */
    public static int fetchedTotal(Production production) {
        return production.fetchedCount();
    }

    /**
     * @return how many items the loaded slates of the production hold, of all kinds: what a returning production still gives back
     */
    public static int archiveTotal(ServerLevel level, Production production) {
        int total = 0;
        for (BlockPos pos : production.slates()) {
            total += slateAt(level, pos).map(ArchiveSlateBlockEntity::used).orElse(0);
        }
        return total;
    }

    /**
     * @return how many items the plan takes from the storage, of all kinds: the total the board shows the fetched progress against
     */
    public static int neededTotal(Production production) {
        return production.plan().raw().stream().mapToInt(Amount::count).sum();
    }

    /**
     * @return what the production still has to fetch, per kind: its plan's raw items minus the fetched ledger. Kinds with nothing left are not listed.
     * These items are reserved in storage.
     */
    public static List<Amount> outstanding(Production production) {
        List<Amount> outstanding = new ArrayList<>();
        for (Amount raw : production.plan().raw()) {
            int left = production.reservedOf(raw.item());
            if (left > 0) {
                outstanding.add(new Amount(raw.item(), left));
            }
        }
        return outstanding;
    }

    /**
     * @return what the storage still holds reserved for the production, per kind: the plan's raw items minus the fetched ledger. Only these items are
     * reserved in the storage and missing from it. Kinds with nothing left, or a returning production, are not listed.
     */
    public static List<Amount> inStorage(Production production) {
        List<Amount> inStorage = new ArrayList<>();
        if (production.stage() == Production.Stage.RETURNING) {
            return inStorage;
        }
        for (Amount raw : production.plan().raw()) {
            int left = production.reservedOf(raw.item());
            if (left > 0) {
                inStorage.add(new Amount(raw.item(), left));
            }
        }
        return inStorage;
    }

    /**
     * @return how many of the kind a golem of the order may take from the container: the count minus what the other productions reserve in it.
     * The order's own reservation is not counted: its golems take its own raw items.
     */
    public static int takeableBy(ServerLevel level, CraftContainer container, ItemStack kind, UUID order) {
        return Math.max(0, CraftPlanning.countKind(container.handler(), kind)
                - reservedAt(level, container.key(), kind, Optional.of(order)));
    }

    /**
     * @return the linked containers of the production's storage, in the order of its links: where its items can go back to
     */
    public static List<CraftContainer> containersOf(ServerLevel level, Production production) {
        return linkedContainers(level, production.workshop());
    }

    /**
     * @return the supply containers of the production's storage, in the order of its links: the containers a golem takes its raw items from
     */
    public static List<CraftContainer> suppliesOf(ServerLevel level, Production production) {
        return containersOf(level, production).stream().filter(CraftContainer::supply).toList();
    }

    /**
     * @return the access spot of a wall the production owns that has room for at least one of the outputs, nearest to the golem and not taken by
     * another golem; empty if none has room or no spot is reachable
     */
    public static Optional<BlockPos> archiveWithRoom(ServerLevel level, Production production, GolemEntity golem, List<Amount> outputs) {
        BlockPos best = null;
        for (ArchiveWall wall : ownedWalls(level, production)) {
            Optional<ArchiveVessel> vessel = ArchiveWalls.vesselOf(level, wall, production.order());
            if (vessel.isEmpty() || !hasRoomForAny(vessel.get(), outputs)) {
                continue;
            }
            for (BlockPos spot : ArchiveAccess.spots(level, golem, wall, true)) {
                if (best == null || reachableFirst(golem).compare(spot, best) < 0) {
                    best = spot;
                }
                break;
            }
        }
        return Optional.ofNullable(best);
    }

    private static boolean hasRoomForAny(ArchiveVessel vessel, List<Amount> outputs) {
        for (Amount output : outputs) {
            if (output.count() > 0 && vessel.room(output.item()) > 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return whether any valid owned wall vessel of the production has room for at least one of the outputs, regardless of whether an access
     * spot is free now
     */
    public static boolean archiveHasRoomForAny(ServerLevel level, Production production, List<Amount> outputs) {
        for (ArchiveWall wall : ownedWalls(level, production)) {
            Optional<ArchiveVessel> vessel = ArchiveWalls.vesselOf(level, wall, production.order());
            if (vessel.isPresent() && hasRoomForAny(vessel.get(), outputs)) {
                return true;
            }
        }
        return false;
    }

    /**
     * The nearest position to the golem first, and the ones it gave up last, see {@link MoveToAndInteract#isUnreachable}.
     */
    public static Comparator<BlockPos> reachableFirst(GolemEntity golem) {
        return Comparator.<BlockPos, Boolean>comparing(pos -> MoveToAndInteract.isUnreachable(golem, pos))
                .thenComparingDouble(pos -> pos.distSqr(golem.blockPosition()));
    }

    /**
     * @return whether the golem gave up every access spot of every wall of the production, or no wall front has a standable spot, so it can do
     * nothing with its items
     */
    static boolean archiveOutOfReach(ServerLevel level, GolemEntity golem, Production production) {
        List<ArchiveWall> walls = ownedWalls(level, production);
        if (walls.isEmpty()) {
            return false;
        }
        for (ArchiveWall wall : walls) {
            for (BlockPos spot : ArchiveAccess.standableSpots(level, golem, wall)) {
                if (!MoveToAndInteract.isUnreachable(golem, spot)) {
                    return false;
                }
            }
        }
        return true;
    }

    /**
     * @return whether the level's workshops hold any production: without one, the production behaviours do nothing but this check
     */
    public static boolean hasAnyProduction(ServerLevel level) {
        return !Workshops.of(level).productions().isEmpty();
    }

    /**
     * @return whether the wall at the index has a valid owned vessel of the order with room for any of the outputs, including room in a partial
     * stack of its kind and refusing overflowed slates
     */
    public static boolean archiveHasRoom(ServerLevel level, UUID order, BlockPos wallIndex, List<Amount> outputs) {
        if (!level.isLoaded(wallIndex)) {
            return false;
        }
        Optional<ArchiveWall> wall = ArchiveWalls.wallAtIndex(level, wallIndex);
        if (wall.isEmpty()) {
            return false;
        }
        Optional<ArchiveVessel> vessel = ArchiveWalls.vesselOf(level, wall.get(), order);
        return vessel.isPresent() && hasRoomForAny(vessel.get(), outputs);
    }

    /**
     * @return whether a slate of the production is unloaded, or belongs to a wall with an unloaded part: the production may still hold items
     * there, and cannot be asked yet
     */
    public static boolean hasUnavailableArchive(ServerLevel level, Production production) {
        for (BlockPos pos : production.slates()) {
            if (!level.isLoaded(pos)) {
                return true;
            }
            Optional<ArchiveWall> wall = ArchiveWalls.formedWall(level, pos);
            if (wall.isPresent() && ArchiveWalls.availability(level, wall.get()) == ArchiveWalls.Availability.UNAVAILABLE) {
                return true;
            }
        }
        return false;
    }

    /**
     * Records raws fetched from storage into a golem's pouch in the production's ledger. The ledger grows by exactly the count, never above the plan's
     * raw count, and goes through {@link Workshops#putProduction} so the per-tick reservation caches are invalidated.
     *
     * @return whether the whole count was recorded; false and no change if the storage had not that many reserved for the production
     */
    public static boolean recordFetched(ServerLevel level, UUID order, ItemStack kind, int count) {
        return recordFetched(level, order, null, kind, count);
    }

    /**
     * Records raws fetched from storage into a golem's pouch in the production's fetched ledger and the golem's work raw account, together in one
     * saved production change.
     *
     * @return whether the whole count was recorded; false and no change if the storage had not that many reserved for the production, or the golem
     * has no work
     */
    public static boolean recordFetched(ServerLevel level, UUID order, UUID golem, ItemStack kind, int count) {
        if (count <= 0 || kind.isEmpty()) {
            return false;
        }
        Workshops data = Workshops.of(level);
        Optional<Production> found = data.production(order);
        if (found.isEmpty() || found.get().stage() != Production.Stage.CRAFTING) {
            return false;
        }
        Production production = found.get();
        if (count > production.reservedOf(kind)) {
            return false;
        }
        List<Work> working = production.working();
        if (golem != null) {
            Optional<Work> work = production.workOf(golem);
            if (work.isEmpty()) {
                return false;
            }
            working = replaceWorkRaw(working, work.get().withRaws(addAmount(work.get().raws(), kind, count)));
        }
        Production updated = production.withFetched(addAmount(production.fetched(), kind, count))
                .withWorking(working);
        if (updated.problem().isPresent()) {
            return false;
        }
        data.putProduction(updated);
        return true;
    }

    private static List<Work> replaceWorkRaw(List<Work> working, Work updated) {
        List<Work> replaced = new ArrayList<>(working.size());
        for (Work work : working) {
            replaced.add(work.golem().equals(updated.golem()) ? updated : work);
        }
        return replaced;
    }

    private static List<Amount> addAmount(List<Amount> amounts, ItemStack kind, int count) {
        List<Amount> added = new ArrayList<>(amounts);
        for (int index = 0; index < added.size(); index++) {
            Amount amount = added.get(index);
            if (ItemStack.isSameItemSameComponents(amount.item(), kind)) {
                added.set(index, new Amount(amount.item(), amount.count() + count));
                return added;
            }
        }
        added.add(new Amount(kind.copyWithCount(1), count));
        return added;
    }

    private static int amountOf(List<Amount> amounts, ItemStack kind) {
        int total = 0;
        for (Amount amount : amounts) {
            if (ItemStack.isSameItemSameComponents(amount.item(), kind)) {
                total += amount.count();
            }
        }
        return total;
    }

    private static List<Amount> takeAmount(List<Amount> amounts, ItemStack kind, int count) {
        List<Amount> left = new ArrayList<>();
        int rest = count;
        for (Amount amount : amounts) {
            if (rest > 0 && ItemStack.isSameItemSameComponents(amount.item(), kind)) {
                int taken = Math.min(rest, amount.count());
                rest -= taken;
                if (amount.count() - taken > 0) {
                    left.add(new Amount(amount.item(), amount.count() - taken));
                }
            } else {
                left.add(amount);
            }
        }
        return left;
    }

    /**
     * Takes raws back out of a production's fetched ledger when unused raw inputs go back to storage, so they are reserved again and the record
     * balances. Goes through {@link Workshops#putProduction}, invalidating the per-tick reservation caches.
     *
     * @return how many raws were taken out of the ledger, up to the count and what the ledger held
     */
    public static int recordReturned(ServerLevel level, UUID order, ItemStack kind, int count) {
        return recordReturned(level, order, null, kind, count);
    }

    /**
     * Takes raws back out of the production's fetched ledger and the golem's work raw account when unused raw inputs go back to storage, together in
     * one saved production change. Only what the work still holds as raws can be returned.
     *
     * @return how many raws were taken out of the ledger, up to the count, what the ledger held and what the work holds as raws
     */
    public static int recordReturned(ServerLevel level, UUID order, UUID golem, ItemStack kind, int count) {
        if (count <= 0 || kind.isEmpty()) {
            return 0;
        }
        Workshops data = Workshops.of(level);
        Optional<Production> found = data.production(order);
        if (found.isEmpty() || found.get().stage() == Production.Stage.RETURNING) {
            return 0;
        }
        Production production = found.get();
        int take = Math.min(count, production.fetchedOf(kind));
        List<Work> working = production.working();
        if (golem != null) {
            Optional<Work> work = production.workOf(golem);
            if (work.isEmpty()) {
                return 0;
            }
            take = Math.min(take, amountOf(work.get().raws(), kind));
            if (take <= 0) {
                return 0;
            }
            working = replaceWorkRaw(working, work.get().withRaws(takeAmount(work.get().raws(), kind, take)));
        }
        if (take <= 0) {
            return 0;
        }
        Production updated = production.withFetched(takeAmount(production.fetched(), kind, take))
                .withWorking(working);
        if (updated.problem().isPresent()) {
            return 0;
        }
        data.putProduction(updated);
        return take;
    }

    /**
     * The ticks of a second: how often each production is resolved, and how often a plan may be asked for an order, see {@link #ask}.
     */
    public static final int TICKS_PER_SECOND = 20;

    /**
     * How long a golem that is not loaded is waited for: a minute. A golem that is back within it keeps its work; one that is not is lost, see
     * {@link ProductionStall}.
     */
    public static final long ORPHAN_TICKS = 60L * TICKS_PER_SECOND;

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
     * (the places, the archives and their owners). Changes of the storage's contents, the claims and the recipes are not in it: they expire by time.
     */
    record AskState(long revision, List<WorkshopPart> parts, WorkshopSettings settings, int research, List<Production> productions) {
    }

    /**
     * The last answer of each order that did not start; see {@link #ask}. Kept in memory and cleared with the server, see {@link #forgetAll}.
     */
    private static final Map<UUID, Asked> ASKED = boundedCache();

    /**
     * @return what the answer of a plan for the workshop depends on, see {@link AskState}
     */
    static AskState askState(ServerLevel level, Workshop workshop) {
        long revision = Workshops.of(level).revision(workshop.id());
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
                ProductionStall.check(level);
            }
        }
    }

    /**
     * Resolves one production. A production is left alone while its workshop's board is unloaded, or a slate or part of its wall is unloaded. A slate
     * that is gone takes its items with it, so the production drops the slate and returns as a whole, see {@link #withoutSlates}. A wall or slate that
     * is unformed or unlinked keeps its items, so the production returns as a whole and the items go back to storage. A production whose workshop or
     * order is gone ends, see {@link #end}. A returning production leaves once nothing is left in it, see {@link #finishReturn}.
     */
    static void resolve(ServerLevel level, Production production) {
        Workshops data = Workshops.of(level);
        Optional<Workshop> workshop = data.get(production.workshop());
        if (workshop.isPresent() && workshop.get().board().isPresent()
                && !level.isLoaded(workshop.get().board().get().pos())) {
            return;
        }
        if (production.slates().stream().anyMatch(pos -> !level.isLoaded(pos))) {
            return;
        }
        for (BlockPos pos : production.slates()) {
            Optional<ArchiveWall> wall = ArchiveWalls.formedWall(level, pos);
            if (wall.isPresent() && ArchiveWalls.availability(level, wall.get()) == ArchiveWalls.Availability.UNAVAILABLE) {
                return;
            }
        }

        Production current = production;
        // A slate that is gone takes its items with it; a wall or slate that is unlinked or unformed keeps them. Either way the production returns
        boolean lost = false;
        for (BlockPos pos : production.slates()) {
            if (slateAt(level, pos).isEmpty() || !isArchivePart(level, workshop, pos)) {
                lost = true;
                break;
            }
        }
        if (lost && production.stage() != Production.Stage.RETURNING) {
            current = production.withStage(Production.Stage.RETURNING).withWorkEnded();
            data.putProduction(current);
            ProductionMachines.dropSpentForOrder(level, production.order());
        }
        if (current.slates().stream().anyMatch(pos -> slateAt(level, pos).isEmpty())) {
            current = withoutSlates(current, pos -> slateAt(level, pos).isEmpty());
            data.putProduction(current);
        }
        // A target that waits for a place ends with the wait: nothing waits in the slates, or the order needs no more (see ProductionFlow.waitsForPlace)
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
     * @return whether the slate position is in a formed archive wall linked to the workshop
     */
    private static boolean isArchivePart(ServerLevel level, Optional<Workshop> workshop, BlockPos pos) {
        if (workshop.isEmpty()) {
            return false;
        }
        Optional<ArchiveWall> wall = ArchiveWalls.formedWall(level, pos);
        return wall.isPresent() && ArchiveWalls.availability(level, wall.get()) == ArchiveWalls.Availability.VALID
                && workshop.get().parts().stream()
                .anyMatch(part -> part.kind() == PartKind.ARCHIVE && part.pos().equals(wall.get().index()));
    }

    /**
     * The production without the slates that are gone: what a gone slate held left with it, see {@link #slateRemoved}.
     *
     * @param gone whether a slate of the production is gone
     * @return the production with the slates that are not gone
     */
    private static Production withoutSlates(Production production, Predicate<BlockPos> gone) {
        List<BlockPos> kept = production.slates().stream().filter(pos -> !gone.test(pos)).toList();
        return production.withSlates(kept);
    }

    /**
     * A slate is broken: its own items drop with it, see {@link ArchiveSlateBlockEntity#preRemoveSideEffects}. The production that owns it drops the
     * slate at once, so the record never counts items that are gone: the production returns as a whole, and ends when nothing is left, see
     * {@link #finishReturn}. Called while the slate's block entity still stands, so the slate at the position is left out explicitly.
     */
    public static void slateRemoved(ServerLevel level, BlockPos pos) {
        Workshops data = Workshops.of(level);
        for (Production production : List.copyOf(data.productions())) {
            if (!production.slates().contains(pos)) {
                continue;
            }
            Production current = withoutSlates(production, gone -> gone.equals(pos) || slateAt(level, gone).isEmpty())
                    .withStage(Production.Stage.RETURNING).withWorkEnded();
            data.putProduction(current);
            ProductionMachines.dropSpentForOrder(level, current.order());
            finishReturn(level, current.order());
        }
    }

    /**
     * Some slates of a wall are no longer part of a formed wall, due to a lost wall or a shrink that removed their block from the wall. Productions
     * owning any of them end and return their remaining items to storage, also from the now unformed slates; the slates stay in the production so
     * the items can be returned. Productions in other blocks of a still valid wall keep going.
     */
    public static void archiveBlocksUnformed(ServerLevel level, Collection<BlockPos> positions) {
        if (positions.isEmpty()) {
            return;
        }
        Workshops data = Workshops.of(level);
        for (Production production : List.copyOf(data.productions())) {
            if (production.stage() == Production.Stage.RETURNING) {
                continue;
            }
            boolean uses = production.slates().stream().anyMatch(positions::contains);
            if (!uses) {
                continue;
            }
            Production current = production.withStage(Production.Stage.RETURNING).withWorkEnded();
            data.putProduction(current);
            ProductionMachines.dropSpentForOrder(level, current.order());
            finishReturn(level, current.order());
        }
    }

    /**
     * Removes a returning production that holds nothing any more: no item in its archives, and work ended so golems return their pouch items as leftovers.
     * Its archives are released. Other stages are left alone.
     */
    static void finishReturn(ServerLevel level, UUID order) {
        Workshops data = Workshops.of(level);
        Optional<Production> found = data.production(order);
        if (found.isEmpty() || found.get().stage() != Production.Stage.RETURNING) {
            return;
        }

        Production production = found.get();
        if (holdsItems(level, production)) {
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
     * Takes what a golem can carry out of one slate of a returning production, into its pouch: as many items of the first kind the storage has room
     * for, up to the pouch's room. The items leave the slate; the pouch's items are leftovers, which the storage takes back, see
     * {@link ReturnLeftovers}.
     *
     * @param containers the containers the golem's storage links, see {@link CraftPlanning#linked}
     * @return how many items went into the pouch; zero if the slate is not of a returning production, is empty, or no kind fits
     */
    public static int returnFromSlate(ServerLevel level, GolemEntity golem, BlockPos pos, List<CraftContainer> containers) {
        Optional<ArchiveSlateBlockEntity> slate = slateAt(level, pos);
        if (slate.isEmpty() || slate.get().owner().isEmpty()) {
            return 0;
        }
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isEmpty()) {
            return 0;
        }

        Optional<Production> found = Workshops.of(level).production(slate.get().owner().get());
        if (found.isEmpty() || found.get().stage() != Production.Stage.RETURNING
                || !found.get().workshop().equals(workshop.get().id())) {
            return 0;
        }

        for (ArchiveContents.Entry entry : slate.get().entries()) {
            int count = Math.min(entry.count(), golem.getPouch().room(entry.item()));
            if (count <= 0 || CraftPlanning.bestReturnTier(level, containers, entry.item().copyWithCount(count)) == CraftPlanning.NO_TIER) {
                continue;
            }

            int taken = slate.get().extract(entry.item(), count);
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
     * Takes items from any returning-production slate accessible from the stand spot: the archive column in front of the spot may hold slates of
     * the wall, formed or already unformed.
     */
    public static int returnFromSpot(ServerLevel level, GolemEntity golem, BlockPos spot, List<CraftContainer> containers) {
        for (BlockPos pos : ArchiveAccess.archiveColumnInFront(level, spot)) {
            if (!(level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity slate) || slate.used() <= 0) {
                continue;
            }
            int moved = returnFromSlate(level, golem, pos, containers);
            if (moved > 0) {
                return moved;
            }
        }
        return 0;
    }

    /**
     * @return whether the slate at the position belongs to a returning production, and holds an item that the storage has room for and the golem's
     * pouch takes: the check of {@link #returnFromSlate}, without moving anything
     */
    public static boolean returnableFrom(ServerLevel level, GolemEntity golem, BlockPos pos, List<CraftContainer> containers) {
        Optional<ArchiveSlateBlockEntity> slate = slateAt(level, pos);
        if (slate.isEmpty() || slate.get().owner().isEmpty()) {
            return false;
        }
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isEmpty()) {
            return false;
        }

        Optional<Production> found = Workshops.of(level).production(slate.get().owner().get());
        if (found.isEmpty() || found.get().stage() != Production.Stage.RETURNING
                || !found.get().workshop().equals(workshop.get().id())) {
            return false;
        }

        for (ArchiveContents.Entry entry : slate.get().entries()) {
            int count = Math.min(entry.count(), golem.getPouch().room(entry.item()));
            if (count > 0 && CraftPlanning.bestReturnTier(level, containers, entry.item().copyWithCount(count)) != CraftPlanning.NO_TIER) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return whether any slate accessible from the stand spot belongs to a returning production and holds an item the storage has room for
     */
    public static boolean returnableFromSpot(ServerLevel level, GolemEntity golem, BlockPos spot, List<CraftContainer> containers) {
        for (BlockPos pos : ArchiveAccess.archiveColumnInFront(level, spot)) {
            if (level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity slate && slate.used() > 0
                    && returnableFrom(level, golem, pos, containers)) {
                return true;
            }
        }
        return false;
    }

    /**
     * How many items the storage cannot take for a returning production: what its archives hold of the kinds that no linked container has room for.
     * Zero for a production with nothing in its archives.
     */
    public static int heldUnstored(ServerLevel level, Workshop workshop, List<CraftContainer> containers) {
        int held = 0;
        for (Production production : returningFor(level, workshop)) {
            for (BlockPos pos : production.slates()) {
                Optional<ArchiveSlateBlockEntity> archive = slateAt(level, pos);
                if (archive.isEmpty() || archive.get().owner().isEmpty()) {
                    continue;
                }
                for (ArchiveContents.Entry entry : archive.get().entries()) {
                    if (CraftPlanning.bestReturnTier(level, containers, entry.item().copyWithCount(1)) == CraftPlanning.NO_TIER) {
                        held += entry.count();
                    }
                }
            }
        }
        return held;
    }

    /**
     * @return how many items of a returning production its archives hold that no linked container of its storage has room for
     */
    public static int heldUnstoredOf(ServerLevel level, Production production) {
        List<CraftContainer> containers = containersOf(level, production);
        int held = 0;
        for (BlockPos pos : production.slates()) {
            Optional<ArchiveSlateBlockEntity> archive = slateAt(level, pos);
            if (archive.isEmpty()) {
                continue;
            }
            for (ArchiveContents.Entry entry : archive.get().entries()) {
                if (CraftPlanning.bestReturnTier(level, containers, entry.item().copyWithCount(1)) == CraftPlanning.NO_TIER) {
                    held += entry.count();
                }
            }
        }
        return held;
    }

    /**
     * Clears the owner of each loaded slate whose owner has no production: a slate is owned only by the production that started it.
     */
    private static void releaseOwnersWithoutProduction(ServerLevel level) {
        for (Workshop workshop : Workshops.of(level).all()) {
            if (!ownedBy(level, Optional.of(workshop))) {
                continue;
            }
            for (WorkshopPart part : workshop.parts()) {
                if (part.kind() != PartKind.ARCHIVE || !level.isLoaded(part.pos())) {
                    continue;
                }
                Optional<ArchiveWall> wall = ArchiveWalls.wallAtIndex(level, part.pos());
                if (wall.isEmpty()) {
                    continue;
                }
                for (BlockPos pos : wall.get().slatePositions()) {
                    if (!level.isLoaded(pos)) {
                        continue;
                    }
                    Optional<ArchiveSlateBlockEntity> slate = slateAt(level, pos);
                    if (slate.isPresent() && slate.get().owner().isPresent()
                            && Workshops.of(level).production(slate.get().owner().get()).isEmpty()) {
                        slate.get().setOwner(Optional.empty());
                    }
                }
            }
        }
    }

    /**
     * Ends the production of the order. A production with empty slates and no work or machine run leaves at once, and its slates are released. One that
     * holds work, a machine run or items in its slates goes to {@link Production.Stage#RETURNING} with its work ended: its slate contents go back to
     * storage and pouches become leftovers, so nothing is lost or duplicated.
     */
    public static void end(ServerLevel level, UUID order) {
        Workshops data = Workshops.of(level);
        Optional<Production> found = data.production(order);
        if (found.isEmpty()) {
            return;
        }

        Production production = found.get();
        // The slates are in the workshop's dimension, which need not be the one of the golem or player that ends the production
        ServerLevel own = data.get(production.workshop()).map(workshop -> ownLevelOf(level, workshop)).orElse(level);
        boolean hasWork = !production.working().isEmpty() || !production.running().isEmpty();
        if (hasWork || holdsItems(own, production)) {
            data.putProduction(production.withStage(Production.Stage.RETURNING).withWorkEnded());
            ProductionMachines.dropSpentForOrder(own, order);
            return;
        }

        release(own, production);
        remove(own, data, production);
        ProductionMachines.dropSpentForOrder(own, order);
    }

    /**
     * Ends every production of a workshop that is dissolved. There is no workshop left to return the items, so the productions are removed at once, and
     * their slates are released with the items in them: an orphan slate keeps its items, see {@link #slateAt}.
     */
    public static void dissolveOf(ServerLevel level, UUID workshop) {
        Workshops data = Workshops.of(level);
        for (Production production : List.copyOf(data.productions())) {
            if (!production.workshop().equals(workshop)) {
                continue;
            }
            for (BlockPos pos : production.slates()) {
                Optional<ArchiveSlateBlockEntity> slate = slateAt(level, pos);
                if (slate.isPresent() && slate.get().owner().equals(Optional.of(production.order()))) {
                    slate.get().setOwner(Optional.empty());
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
     * Releases the loaded slates the production owns, if they are empty: their owner is cleared. A slate with items, or an unloaded slate, keeps its
     * owner.
     */
    static void release(ServerLevel level, Production production) {
        for (BlockPos pos : production.slates()) {
            Optional<ArchiveSlateBlockEntity> slate = slateAt(level, pos);
            if (slate.isPresent() && slate.get().owner().equals(Optional.of(production.order())) && slate.get().used() == 0) {
                slate.get().setOwner(Optional.empty());
            }
        }
    }

    /**
     * @return whether a slate of the production holds items, or may hold them as it or part of its wall is unloaded, so the production cannot
     * just leave
     */
    static boolean holdsItems(ServerLevel level, Production production) {
        if (hasUnavailableArchive(level, production)) {
            return true;
        }
        for (BlockPos pos : production.slates()) {
            Optional<ArchiveSlateBlockEntity> slate = slateAt(level, pos);
            if (slate.isPresent() && slate.get().used() > 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return the archive slate at the position, if its chunk is loaded and a slate block entity is there
     */
    static Optional<ArchiveSlateBlockEntity> slateAt(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || !(level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity slate)) {
            return Optional.empty();
        }
        return Optional.of(slate);
    }
}
