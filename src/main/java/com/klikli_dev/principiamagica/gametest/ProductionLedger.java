// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatch;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.MachineRun;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Span;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Step;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWalls;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The ledger of a production, checked on every tick. Two ledgers hold at once:
 * <ul>
 *     <li>The world: each raw item of the plan is counted everywhere it can be, the containers of the test area, the golems' pouches, the items on the
 *     ground, the players' inventories, the delivery records of the workshop, and the archives of the production. Its count never changes, except by the
 *     crafts, see {@link #craftedChange}.</li>
 *     <li>The record: the fetched ledger never passes the plan's raw count, and for every kind of the plan the items in the archives, in the pouches of
 *     the golems with work and in the production's machines are the fetched raws, plus the outputs of the crafts done, minus their inputs, minus what
 *     was delivered, see {@link #balance}. Unfetched raws stay in storage and are not held by the production. A craft in a furnace is done once its
 *     input is gone. A returning production holds no more than it held: what leaves it goes back to the storage, see {@link #checkRecord}.</li>
 * </ul>
 * Each check is one pass over the test area, so a scene asks for the ledger on every tick only while it runs.
 */
final class ProductionLedger {

    private ProductionLedger() {
    }

    /** What a check says when it fails: a scene fails its test, a random run fails with its seed. */
    @FunctionalInterface
    interface Fail {
        void require(boolean ok, String what);
    }

    /**
     * The count of each item everywhere, taken when a scene starts: the reference the ledger checks against.
     *
     * @param helper  the helper of the scene
     * @param golems  the golems of the workshop, whose pouches and loads are counted
     * @param players the players of the scene, whose inventories are counted
     * @param workshop the workshop, whose delivery records are counted
     * @param items   the items to count, the raw items of the plan
     * @return the count of each item, in the order given
     */
    static Map<Item, Integer> start(GameTestHelper helper, List<GolemEntity> golems, List<ServerPlayer> players, UUID workshop, List<Item> items) {
        // Items dropped by an earlier scene in this area would be counted as this scene's, so the area starts without ground items
        for (ItemEntity entity : helper.getLevel().getEntitiesOfClass(ItemEntity.class, WorkshopLedgerGameTests.area(helper))) {
            entity.discard();
        }
        List<BlockPos> archives = archivesOf(helper.getLevel(), workshop, null);
        Map<Item, Integer> totals = new LinkedHashMap<>();
        for (Item item : items) {
            totals.put(item, worldCount(helper, golems, players, workshop, item, archives));
        }
        return totals;
    }

    /**
     * @return how many of the item the scene holds everywhere: see the class comment. The archives are the given positions, the production's and the
     * workshop's.
     */
    static int worldCount(GameTestHelper helper, List<GolemEntity> golems, List<ServerPlayer> players, UUID workshop, Item item, List<BlockPos> archives) {
        int total = WorkshopLedgerGameTests.everywhere(helper, golems, players, workshop, item);
        ServerLevel level = helper.getLevel();
        for (BlockPos pos : archives) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity archive) {
                total += archive.count(new ItemStack(item));
            }
        }
        return total;
    }

    /**
     * Checks the ledger on every tick from the first to the last. A scene succeeds one tick after its last check, never on it: succeeding discards the
     * structure's entities, so a check after the success would find the items gone, see {@link WorkshopLedgerGameTests#FINISH}.
     *
     * @param last the last tick that is checked; the scene finishes on the tick after it
     */
    static void everyTick(GameTestHelper helper, int last, UUID workshop, UUID order, List<GolemEntity> golems, List<ServerPlayer> players,
                          Map<Item, Integer> start) {
        for (int tick = 1; tick <= last; tick++) {
            helper.runAfterDelay(tick, () -> check(helper, workshop, order, golems, players, start));
        }
    }

    /**
     * @return the archive slates the ledger counts: the slates of the workshop's archive walls and the production's slates, each once
     */
    private static List<BlockPos> archivesOf(ServerLevel level, UUID workshop, Production production) {
        Set<BlockPos> slates = new LinkedHashSet<>();
        Workshops.of(level).get(workshop).ifPresent(found -> {
            for (WorkshopPart part : found.parts()) {
                if (part.kind() != PartKind.ARCHIVE || !level.isLoaded(part.pos())) {
                    continue;
                }
                ArchiveWalls.wallAtIndex(level, part.pos()).ifPresent(wall -> slates.addAll(wall.slatePositions()));
            }
        });
        if (production != null) {
            slates.addAll(production.slates());
        }
        return List.copyOf(slates);
    }

    /** The crafted change of the finished productions of each order: a production that ends keeps its crafts in the counts. */
    private static final Map<UUID, Map<Item, Integer>> CARRIED = new HashMap<>();

    /** The crafted change of the order's current production, as the last check saw it. */
    private static final Map<UUID, Map<Item, Integer>> CURRENT = new HashMap<>();

    /** The orders whose current production has made progress, see {@link #fresh}. */
    private static final Set<UUID> PROGRESSED = new HashSet<>();

    /** The delivered count of each order when its production started, see {@link #balance}: the deliveries of the production are counted from it. */
    private static final Map<UUID, Integer> DELIVERED_AT_START = new HashMap<>();

    /** The held items of each order's production at the last check, all kinds together, while it is not collecting: see {@link #checkRecord}. */
    private static final Map<UUID, Integer> LAST_HELD = new HashMap<>();

    /**
     * @return whether the production has made no progress yet: nothing fetched, no finished crafts and no work
     */
    private static boolean fresh(Production production) {
        return production.fetched().isEmpty() && production.finished().isEmpty() && production.working().isEmpty()
                && production.running().isEmpty();
    }

    /**
     * @return how much the crafts done in the production's machines changed the count of the kind: a craft whose input is no longer in the furnace is
     * done, whether its result is still there or not
     */
    static int machineChange(ServerLevel level, Production production, ItemStack kind) {
        int change = 0;
        for (MachineRun run : production.running()) {
            Optional<MachineBatch> batch = Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), run.machine()));
            if (batch.isPresent() && level.getBlockEntity(run.machine()) instanceof AbstractFurnaceBlockEntity furnace) {
                MachineRecipe.Input input = batch.get().recipe().inputs().getFirst();
                int left = ItemStack.isSameItemSameComponents(furnace.getItem(0), input.item()) ? furnace.getItem(0).getCount() : 0;
                change += craftChange(production, run.step(), Math.max(0, run.crafts() - left / input.count()), kind);
            }
        }
        return change;
    }

    /**
     * @return how many of the kind are in the input and the result slot of the production's furnaces
     */
    private static int inMachines(ServerLevel level, Production production, ItemStack kind) {
        int held = 0;
        for (MachineRun run : production.running()) {
            if (level.getBlockEntity(run.machine()) instanceof AbstractFurnaceBlockEntity furnace) {
                for (int slot : new int[]{0, 2}) {
                    if (ItemStack.isSameItemSameComponents(furnace.getItem(slot), kind)) {
                        held += furnace.getItem(slot).getCount();
                    }
                }
            }
        }
        return held;
    }

    /**
     * Keeps the crafted change of the order's productions: when a production ends, or a new one replaces a production that made progress, the change of
     * the one before is carried over, since its inputs are gone for good. The change of the current production is read on every check.
     */
    static void observe(ServerLevel level, UUID order, Production production, Set<Item> items) {
        Map<Item, Integer> current = CURRENT.computeIfAbsent(order, found -> new HashMap<>());
        Map<Item, Integer> carried = CARRIED.computeIfAbsent(order, found -> new HashMap<>());
        if (production == null || (fresh(production) && PROGRESSED.contains(order))) {
            current.forEach((item, change) -> carried.merge(item, change, Integer::sum));
            current.clear();
            PROGRESSED.remove(order);
        }
        if (production == null) {
            return;
        }
        for (Item item : items) {
            current.put(item, craftedChange(production, new ItemStack(item)) + machineChange(level, production, new ItemStack(item)));
        }
        if (!fresh(production)) {
            PROGRESSED.add(order);
        }
    }

    static int carriedChange(UUID order, Item item) {
        return CARRIED.getOrDefault(order, Map.of()).getOrDefault(item, 0) + CURRENT.getOrDefault(order, Map.of()).getOrDefault(item, 0);
    }

    /**
     * @return how much the crafts made so far changed the count of the kind: each made craft takes its planned inputs out of the world and puts its
     * planned results into it, whether it is finished or still in a golem's pouch. A step's amounts divide evenly per craft, as the plan builds them.
     */
    static int craftedChange(Production production, ItemStack kind) {
        int change = 0;
        for (Span span : production.finished()) {
            change += craftChange(production, span.step(), span.count(), kind);
        }
        for (Work work : production.working()) {
            change += craftChange(production, work.step(), work.made(), kind);
        }
        return change;
    }

    private static int craftChange(Production production, int stepIndex, int done, ItemStack kind) {
        Step step = production.plan().steps().get(stepIndex);
        int change = 0;
        for (Amount made : step.produces()) {
            if (ItemStack.isSameItemSameComponents(made.item(), kind)) {
                change += made.count() * done / step.crafts();
            }
        }
        for (Amount used : step.consumes()) {
            if (ItemStack.isSameItemSameComponents(used.item(), kind)) {
                change -= used.count() * done / step.crafts();
            }
        }
        return change;
    }

    /**
     * @return every kind the production's plan names: its raw items, the items of its steps, and its target, each once
     */
    static List<ItemStack> kindsOf(Production production) {
        List<ItemStack> kinds = new ArrayList<>();
        for (Amount raw : production.plan().raw()) {
            addKind(kinds, raw.item());
        }
        for (Step step : production.plan().steps()) {
            for (Amount used : step.consumes()) {
                addKind(kinds, used.item());
            }
            for (Amount made : step.produces()) {
                addKind(kinds, made.item());
            }
        }
        addKind(kinds, production.plan().target());
        return kinds;
    }

    private static void addKind(List<ItemStack> kinds, ItemStack kind) {
        for (ItemStack known : kinds) {
            if (ItemStack.isSameItemSameComponents(known, kind)) {
                return;
            }
        }
        kinds.add(kind.copyWithCount(1));
    }

    /**
     * @return how many of the kind the production holds: in its archives, and in the pouches of the golems that hold its work. The items a golem has
     * taken out of the archives, and the outputs it has not put back yet, are in its pouch, so they count
     */
    static int heldOf(ServerLevel level, Production production, List<GolemEntity> golems, ItemStack kind) {
        int held = 0;
        for (BlockPos pos : production.slates()) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity archive) {
                held += archive.count(kind);
            }
        }
        for (GolemEntity golem : golems) {
            if (production.workOf(golem.getUUID()).isPresent()) {
                held += golem.getPouch().count(stack -> ItemStack.isSameItemSameComponents(stack, kind));
            }
        }
        return held + inMachines(level, production, kind);
    }

    /**
     * @return what the record says the production holds of the kind: the raws it has fetched, plus the crafts' changes, minus what was delivered when
     * the kind is the target. Unfetched raws stay in storage and are not held by the production yet; nothing is counted for a golem that does not hold
     * the work, see {@link #heldOf}
     */
    static int expectedOf(Production production, ItemStack kind, int delivered) {
        int expected = production.fetchedOf(kind) + craftedChange(production, kind);
        if (ItemStack.isSameItemSameComponents(kind, production.plan().target())) {
            expected -= delivered;
        }
        return expected;
    }

    /**
     * The strict balance of a production that crafts: for every kind, what the archives and the working golems hold is what the record says. The deliveries
     * of the order since the production started count against the target. Nothing is checked for an order that is gone: its production ends.
     */
    static void balance(ServerLevel level, UUID workshop, Production production, List<GolemEntity> golems, Fail fail) {
        Optional<Order> order = Workshops.of(level).get(workshop).flatMap(found -> found.order(production.order()));
        if (order.isEmpty()) {
            return;
        }
        int delivered = order.get().delivered() - DELIVERED_AT_START.getOrDefault(production.order(), 0);
        for (ItemStack kind : kindsOf(production)) {
            int held = heldOf(level, production, golems, kind);
            int expected = expectedOf(production, kind, delivered) + machineChange(level, production, kind);
            fail.require(held == expected, "The record balances for " + kind + ": " + held + " held in archives and pouches of the working golems, "
                    + expected + " expected: fetched " + production.fetchedOf(kind) + ", crafted " + craftedChange(production, kind) + ", delivered "
                    + (ItemStack.isSameItemSameComponents(kind, production.plan().target()) ? delivered : 0) + " (stage " + production.stage()
                    + ", finished " + production.finished() + ", working " + production.working() + ")");
        }
    }

    /**
     * The record of a production, checked on a tick. The fetched ledger never passes the plan's raw count. Crafting and delivering hold the
     * {@link #balance} against the fetched ledger, so unfetched raws in storage are not counted as held. A returning production holds no more than
     * on the tick before: its items only go back to the storage, and nothing is added.
     *
     * @param level      the level of the workshop
     * @param workshop   the workshop of the order
     * @param production the production, as it is on the tick
     * @param golems     the golems of the scene, whose pouches are counted
     * @param fail       what a failed check says
     */
    static void checkRecord(ServerLevel level, UUID workshop, Production production, List<GolemEntity> golems, Fail fail) {
        UUID order = production.order();
        for (Amount raw : production.plan().raw()) {
            ItemStack kind = raw.item();
            int fetched = production.fetchedOf(kind);
            fail.require(fetched <= raw.count(), "Fetched raws are within the plan: " + fetched + " of " + raw.count());
        }

        if (fresh(production)) {
            DELIVERED_AT_START.put(order, Workshops.of(level).get(workshop).flatMap(found -> found.order(order)).map(Order::delivered).orElse(0));
        }

        if (production.stage() == Production.Stage.CRAFTING || production.stage() == Production.Stage.DELIVERING) {
            balance(level, workshop, production, golems, fail);
        }
        int held = 0;
        for (ItemStack kind : kindsOf(production)) {
            held += heldOf(level, production, golems, kind);
        }
        if (production.stage() == Production.Stage.RETURNING && LAST_HELD.containsKey(order)) {
            fail.require(held <= LAST_HELD.get(order), "A returning production gives items back and takes none: " + held + " held, "
                    + LAST_HELD.get(order) + " on the tick before");
        }
        LAST_HELD.put(order, held);
    }

    /**
     * Checks the ledger of the production of the order, at the current tick: the counts of the items are the start's, and the record holds, see
     * {@link #checkRecord}. Without a production the counts are checked alone, which is what the end of a production must keep.
     *
     * @param helper    the helper of the scene
     * @param workshop  the workshop of the order
     * @param order     the order whose production is checked
     * @param golems    the golems of the workshop
     * @param players   the players of the scene
     * @param start     the counts taken at the start, see {@link #start}
     */
    static void check(GameTestHelper helper, UUID workshop, UUID order, List<GolemEntity> golems, List<ServerPlayer> players, Map<Item, Integer> start) {
        ServerLevel level = helper.getLevel();
        Production production = Productions.of(level, order).orElse(null);
        // The archives of the workshop, not only the production's: a scene cleans its production up on the last tick, in no fixed order with this check
        List<BlockPos> archives = archivesOf(level, workshop, production);
        observe(level, order, production, start.keySet());
        for (Map.Entry<Item, Integer> entry : start.entrySet()) {
            int now = worldCount(helper, golems, players, workshop, entry.getKey(), archives);
            int expected = entry.getValue() + carriedChange(order, entry.getKey());
            helper.assertTrue(now == expected, "The ledger balances: " + now + " of " + entry.getKey() + " now, " + expected
                    + " expected from " + entry.getValue() + " at the start; " + breakdown(helper, golems, players, workshop, entry.getKey(), archives)
                    + "; production " + (production == null ? "gone" : production.stage() + " finished " + production.finished() + " working "
                    + production.working()));
        }
        if (production == null) {
            LAST_HELD.remove(order);
            return;
        }
        checkRecord(level, workshop, production, golems, helper::assertTrue);
    }

    /**
     * @return where the items of the kind are, for a failed check: the archives, the pouches, and the ground near the golems, by place
     */
    private static String breakdown(GameTestHelper helper, List<GolemEntity> golems, List<ServerPlayer> players, UUID workshop, Item item,
                                    List<BlockPos> archives) {
        ServerLevel level = helper.getLevel();
        int inArchives = 0;
        for (BlockPos pos : archives) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof ArchiveSlateBlockEntity archive) {
                inArchives += archive.count(new ItemStack(item));
            }
        }
        int inPouches = 0;
        for (GolemEntity golem : golems) {
            for (ItemStack stack : golem.getPouch().stacks()) {
                if (stack.is(item)) {
                    inPouches += stack.getCount();
                }
            }
        }
        int ground = level.getEntitiesOfClass(ItemEntity.class, WorkshopLedgerGameTests.area(helper)).stream()
                .filter(entity -> entity.getItem().is(item)).mapToInt(entity -> entity.getItem().getCount()).sum();
        StringBuilder loads = new StringBuilder();
        for (GolemEntity golem : golems) {
            loads.append(" [").append(golem.getUUID().toString(), 0, 4).append(" run ").append(golem.getCraftRun() == null ? "none"
                    : golem.getCraftRun().toString().substring(0, Math.min(120, golem.getCraftRun().toString().length()))).append(" pouch ")
                    .append(golem.getPouch().stacks()).append(']');
        }
        return "archives " + inArchives + ", pouches " + inPouches + ", ground " + ground + ", everywhere " + WorkshopLedgerGameTests.everywhere(helper,
                golems, players, workshop, item) + ", golems" + loads;
    }
}
