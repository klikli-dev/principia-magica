// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

/**
 * Keeps the craftables of a loaded workshop current without a board open, so whoever leaves can still order from afar what it makes, see
 * {@link CraftableCache}. A workshop is counted when its tablets, shelves or parts changed, which is batched by the next look, and otherwise about
 * once a minute, each workshop at its own offset within the minute. The count runs in {@link CraftableCounts}, in its budgeted steps.
 * <p>
 * A workshop that is asleep is not counted: a partly loaded workshop does not show its whole list, so its saved list is kept as it is. A count that
 * changes nothing writes nothing, see {@link Workshops#cacheCraftables}.
 */
public final class CraftableKeeper {

    /**
     * How often a loaded workshop is counted again without a change: about a minute.
     */
    public static final long PERIOD_TICKS = 1200L;

    /**
     * How often the workshops are looked at. A change is counted at the next look.
     */
    public static final long LOOK_TICKS = 20L;

    /**
     * The workshops whose tablets, shelves or parts changed since the last look.
     */
    private static final Set<UUID> CHANGED = new HashSet<>();

    /**
     * The game time each workshop is next counted at, without a change.
     */
    private static final Map<UUID, Long> NEXT = new HashMap<>();

    private static long looks;
    private static long checks;
    private static long counts;

    private CraftableKeeper() {
    }

    /**
     * A tablet, a shelf or a part of the workshop changed, or the workshop is new: it is counted at the next look.
     */
    public static void changed(UUID workshop) {
        CHANGED.add(workshop);
    }

    /**
     * @return how many finished counts the keeper took, asleep or not, for the tests
     */
    public static long counts() {
        return counts;
    }

    /**
     * @return how many workshops the keeper looked at because they were due or changed, for the tests and the work measure
     */
    public static long checks() {
        return checks;
    }

    /**
     * @return how many looks the keeper made: one per {@link #LOOK_TICKS}, whatever the number of workshops
     */
    public static long looks() {
        return looks;
    }

    /**
     * The server tick hook: every {@link #LOOK_TICKS}, the workshops that changed or are due are counted.
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long now = server.overworld().getGameTime();
        if (now % LOOK_TICKS == 0) {
            look(server, now);
        }
    }

    /**
     * Forgets everything when the server stops, so a later world starts clean.
     */
    public static void onServerStopped(ServerStoppedEvent event) {
        CHANGED.clear();
        NEXT.clear();
    }

    /**
     * Looks at every workshop: the ones that changed, and the ones whose period is due, are asked to be counted, unless they are asleep or already
     * being counted.
     */
    static void look(MinecraftServer server, long now) {
        looks++;
        List<Workshop> all = Workshops.of(server.overworld()).all();
        Set<UUID> known = new HashSet<>();
        for (Workshop workshop : all) {
            UUID id = workshop.id();
            known.add(id);
            boolean changed = CHANGED.remove(id);
            long next = NEXT.computeIfAbsent(id, key -> now + phase(key));
            if (!changed && now < next) {
                continue;
            }

            checks++;
            if (CraftableCounts.wanted(id)) {
                // A count is under way; a change made since it started is counted at the next look
                if (changed) {
                    CHANGED.add(id);
                }
                continue;
            }

            NEXT.put(id, now + PERIOD_TICKS);
            ServerLevel level = CraftableCounts.levelOf(server, workshop);
            if (level != null && !WorkshopSleep.asleep(level, workshop)) {
                CraftableCounts.want(id);
            }
        }
        NEXT.keySet().retainAll(known);
        CHANGED.retainAll(known);
    }

    /**
     * The offset of the workshop within the period, so the periodic counts of the workshops are spread over the minute.
     */
    private static long phase(UUID workshop) {
        return Math.floorMod(workshop.hashCode(), PERIOD_TICKS);
    }

    /**
     * Called when a count the keeper asked for has finished: keeps its craftables, if the workshop is whole, which means not asleep.
     */
    static void finished(ServerLevel level, Workshop workshop, List<CraftableCounts.Count> counted) {
        counts++;
        if (WorkshopSleep.asleep(level, workshop)) {
            return;
        }
        keep(level, workshop, counted);
    }

    /**
     * Keeps the counts as the craftables of the workshop: each one whose recipe is known, with the results per craft that its orders need. Written
     * only if the list changed, see {@link Workshops#cacheCraftables}. Counts that are not known yet are left out.
     */
    public static void keep(ServerLevel level, Workshop workshop, List<CraftableCounts.Count> counted) {
        List<CraftableCache.Entry> entries = new ArrayList<>();
        for (CraftableCounts.Count count : counted) {
            if (count.amount() < 0) {
                continue;
            }

            OptionalInt perCraft = WorkshopOrders.perCraft(level, workshop, count.result());
            if (perCraft.isPresent() && entries.size() < CraftableCache.MAX_ENTRIES) {
                entries.add(new CraftableCache.Entry(count.result(), perCraft.getAsInt(), count.amount()));
            }
        }
        Workshops.of(level).cacheCraftables(workshop.id(), level.getGameTime(), entries);
    }
}
