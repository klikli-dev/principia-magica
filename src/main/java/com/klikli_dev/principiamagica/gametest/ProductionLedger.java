// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Span;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Step;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * The ledger of a production, checked on every tick: each raw item of the plan is counted everywhere it can be, and the count never changes. Everywhere
 * is the containers of the test area, the golems' pouches, the items on the ground, the players' inventories, the delivery records of the workshop, and
 * the silos of the production. On top of the count, the record must agree with the silos and the golems: the silos hold what the record collected, the
 * golems carry what the record says they carry, and collected and carried never pass the plan's raw count.
 * <p>
 * Each check is one pass over the test area, so a scene asks for the ledger on every tick only while it runs.
 */
final class ProductionLedger {

    private ProductionLedger() {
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
        List<BlockPos> silos = silosOf(helper.getLevel(), workshop, null);
        Map<Item, Integer> totals = new LinkedHashMap<>();
        for (Item item : items) {
            totals.put(item, worldCount(helper, golems, players, workshop, item, silos));
        }
        return totals;
    }

    /**
     * @return how many of the item the scene holds everywhere: see the class comment. The silos are the given positions, the production's and the
     * workshop's.
     */
    static int worldCount(GameTestHelper helper, List<GolemEntity> golems, List<ServerPlayer> players, UUID workshop, Item item, List<BlockPos> silos) {
        int total = WorkshopLedgerGameTests.everywhere(helper, golems, players, workshop, item);
        ServerLevel level = helper.getLevel();
        for (BlockPos pos : silos) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof SiloBlockEntity silo) {
                total += silo.count(new ItemStack(item));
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
     * @return the silos the ledger counts: the workshop's silo parts and the production's silos, each once
     */
    private static List<BlockPos> silosOf(ServerLevel level, UUID workshop, Production production) {
        Set<BlockPos> silos = new LinkedHashSet<>();
        Workshops.of(level).get(workshop).ifPresent(found -> found.parts().stream()
                .filter(part -> part.kind() == PartKind.SILO).map(WorkshopPart::pos).forEach(silos::add));
        if (production != null) {
            silos.addAll(production.silos());
        }
        return List.copyOf(silos);
    }

    /**
     * @return where the items of the kind are, for a failed check: the silos, the pouches, and the ground near the golems, by place
     */
    /** The crafted change of the finished productions of each order: a production that ends keeps its crafts in the counts. */
    private static final Map<UUID, Map<Item, Integer>> CARRIED = new HashMap<>();

    /** The crafted change of the order's current production, as the last check saw it. */
    private static final Map<UUID, Map<Item, Integer>> CURRENT = new HashMap<>();

    /** The orders whose current production has made progress, see {@link #fresh}. */
    private static final Set<UUID> PROGRESSED = new HashSet<>();

    /**
     * @return whether the production has made no progress: it only collects, and has no finished crafts or work
     */
    private static boolean fresh(Production production) {
        return production.stage() == Production.Stage.COLLECTING && production.finished().isEmpty() && production.working().isEmpty()
                && production.collected().isEmpty();
    }

    /**
     * Keeps the crafted change of the order's productions: when a production ends, or a new one replaces a production that made progress, the change of
     * the one before is carried over, since its inputs are gone for good. The change of the current production is read on every check.
     */
    private static void observe(UUID order, Production production, Set<Item> items) {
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
            current.put(item, craftedChange(production, item));
        }
        if (!fresh(production)) {
            PROGRESSED.add(order);
        }
    }

    private static int carriedChange(UUID order, Item item) {
        return CARRIED.getOrDefault(order, Map.of()).getOrDefault(item, 0) + CURRENT.getOrDefault(order, Map.of()).getOrDefault(item, 0);
    }

    /**
     * @return how much the crafts made so far changed the count of the item: each made craft takes its planned inputs out of the world and puts its
     * planned results into it, whether it is finished or still in a golem's pouch. A step's amounts divide evenly per craft, as the plan builds them.
     */
    static int craftedChange(Production production, Item item) {
        int change = 0;
        for (Span span : production.finished()) {
            change += craftChange(production, span.step(), span.count(), item);
        }
        for (Work work : production.working()) {
            change += craftChange(production, work.step(), work.made(), item);
        }
        return change;
    }

    private static int craftChange(Production production, int stepIndex, int done, Item item) {
        Step step = production.plan().steps().get(stepIndex);
        int change = 0;
        for (Amount made : step.produces()) {
            if (made.item().is(item)) {
                change += made.count() * done / step.crafts();
            }
        }
        for (Amount used : step.consumes()) {
            if (used.item().is(item)) {
                change -= used.count() * done / step.crafts();
            }
        }
        return change;
    }

    private static String breakdown(GameTestHelper helper, List<GolemEntity> golems, List<ServerPlayer> players, UUID workshop, Item item,
                                    List<BlockPos> silos) {
        ServerLevel level = helper.getLevel();
        int inSilos = 0;
        for (BlockPos pos : silos) {
            if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof SiloBlockEntity silo) {
                inSilos += silo.count(new ItemStack(item));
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
                    : golem.getCraftRun().toString().substring(0, Math.min(120, golem.getCraftRun().toString().length()))).append(" load ").append(golem.getLoad() == null ? "none"
                    : golem.getLoad().item() + " x" + golem.getLoad().count()).append(" pouch ").append(golem.getPouch().stacks()).append(']');
        }
        return "silos " + inSilos + ", pouches " + inPouches + ", ground " + ground + ", everywhere " + WorkshopLedgerGameTests.everywhere(helper,
                golems, players, workshop, item) + ", golems" + loads;
    }

    /**
     * Checks the ledger of the production of the order, at the current tick: the counts of the items are the start's, the silos hold what the record
     * collected, the golems carry what the record says, and collected and carried never pass the plan. Without a production the counts are checked
     * alone, which is what the end of a production must keep.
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
        // The silos of the workshop, not only the production's: a scene cleans its production up on the last tick, in no fixed order with this check
        List<BlockPos> silos = silosOf(level, workshop, production);
        observe(order, production, start.keySet());
        for (Map.Entry<Item, Integer> entry : start.entrySet()) {
            int now = worldCount(helper, golems, players, workshop, entry.getKey(), silos);
            int expected = entry.getValue() + carriedChange(order, entry.getKey());
            helper.assertTrue(now == expected, "The ledger balances: " + now + " of " + entry.getKey() + " now, " + expected
                    + " expected from " + entry.getValue() + " at the start; " + breakdown(helper, golems, players, workshop, entry.getKey(), silos)
                    + "; production " + (production == null ? "gone" : production.stage() + " finished " + production.finished() + " working "
                    + production.working()));
        }
        if (production == null) {
            return;
        }

        for (Amount raw : production.plan().raw()) {
            ItemStack kind = raw.item();
            int collected = production.collectedOf(kind);
            int carried = production.carriedOf(kind);
            helper.assertTrue(collected + carried <= raw.count(), "Collected and carried are within the plan: " + collected + " + " + carried
                    + " of " + raw.count());
            int inSilos = 0;
            for (BlockPos pos : production.silos()) {
                if (level.isLoaded(pos) && level.getBlockEntity(pos) instanceof SiloBlockEntity silo) {
                    inSilos += silo.count(kind);
                }
            }
            helper.assertTrue(inSilos == collected, "The silos hold what the record collected: " + inSilos + " against " + collected);
        }

        int loads = 0;
        for (GolemEntity golem : golems) {
            var load = golem.getLoad();
            if (load != null && load.order().equals(order)) {
                boolean recorded = production.carried().stream().anyMatch(carry -> carry.golem().equals(golem.getUUID())
                        && carry.count() == load.count() && ItemStack.isSameItemSameComponents(carry.item(), load.item()));
                helper.assertTrue(recorded, "A golem's load is the record's entry of it: " + load);
                loads++;
            }
        }
        helper.assertTrue(loads == production.carried().size(), "The golems with a load are the record's carries: " + loads
                + " against " + production.carried().size());
    }
}
