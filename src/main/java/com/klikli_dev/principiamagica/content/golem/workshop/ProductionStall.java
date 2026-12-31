// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemMode;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWall;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Step;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentPatch;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * The one rule for every golem that holds a part of a production, a claim on raw items, a load of them, or a work at a mat, a machine or an archive: it
 * keeps it only while it makes progress. Progress is a change of what it holds, or, for a golem that works, coming nearer to the block it walks to
 * than it has been since that change.
 * <p>
 * A golem without progress for {@link #STALL_TICKS} gives up the block it was after, and leaves it alone for a while. A golem that holds nothing of
 * the production loses its claim, so another golem can do it. One that holds items first brings them back to the archives, and the claim is free once
 * they are there; without progress on that for another {@link #STALL_TICKS} it is lost, as with a dead golem, and the production ends. A golem that
 * is not loaded for {@link Productions#ORPHAN_TICKS} is lost the same way. No time counts while the workshop's board does not tick.
 * <p>
 * The blocks the golems gave up are kept for the board, which names the block no golem gets to, see {@link #unreachable}. Everything here is in
 * memory: after a restart the waits start anew.
 */
public final class ProductionStall {

    /**
     * How long a golem may go without progress.
     */
    public static final long STALL_TICKS = 30L * Productions.TICKS_PER_SECOND;

    /**
     * How long the board remembers that a golem gave up a block, unless the golem gets to it after all.
     */
    public static final long FAILED_TICKS = 4 * STALL_TICKS;

    /**
     * How much nearer, in blocks, a golem has to get for its walk to count as progress.
     */
    private static final double NEARER = 1.0;

    private static final Map<UUID, Track> TRACKS = new HashMap<>();

    /**
     * For each golem, the blocks it gave up and until when that is remembered.
     */
    private static final Map<UUID, Map<BlockPos, Long>> FAILED = new HashMap<>();

    private ProductionStall() {
    }

    /**
     * A stack as a value.
     */
    private record Held(Item item, DataComponentPatch components, int count) {
        static Held of(ItemStack stack, int count) {
            return new Held(stack.getItem(), stack.getComponentsPatch(), count);
        }
    }

    /**
     * What a golem holds of a production: any change of it is progress.
     */
    private record Holdings(List<Integer> crafts, List<Held> outputs, List<Held> pouch) {
    }

    /**
     * What was last seen of one golem.
     */
    private static final class Track {
        private final Map<BlockPos, Double> nearest = new HashMap<>();
        private @Nullable Holdings holdings;
        private long since;
        private long seen;
        private long missingSince = -1;
        private boolean returning;
        /** Whether the golem's pouch held items when it was last seen; a golem never seen is taken to hold some. */
        private boolean holds = true;

        private Track(long now) {
            this.since = now;
            this.seen = now;
        }
    }

    /**
     * A golem leaves the level and may come back. Whether it takes items with it decides what its loss means, so that is noted as it goes: the last
     * look at it may be a second old.
     */
    public static void unloading(GolemEntity golem) {
        long now = golem.level().getGameTime();
        Track track = TRACKS.computeIfAbsent(golem.getUUID(), found -> new Track(now));
        track.seen = now;
        track.holds = !golem.getPouch().isEmpty();
    }

    /**
     * Looks at every golem of every production of the level, once a second.
     */
    static void check(ServerLevel level) {
        long now = level.getGameTime();
        Workshops data = Workshops.of(level);
        for (Production production : data.productions()) {
            Optional<Workshop> workshop = data.get(production.workshop());
            // Where nothing ticks, no golem can make progress, and none is to blame
            if (!Productions.ownedBy(level, workshop)
                    || workshop.flatMap(Workshop::board).map(board -> !level.isPositionEntityTicking(board.pos())).orElse(false)) {
                continue;
            }

            Set<UUID> golems = new LinkedHashSet<>();
            production.working().forEach(work -> golems.add(work.golem()));
            for (UUID golem : golems) {
                data.production(production.order()).ifPresent(current -> observe(level, current, golem, now));
            }
        }
        TRACKS.values().removeIf(track -> now - track.seen > 2L * Productions.TICKS_PER_SECOND);
        FAILED.values().forEach(failed -> failed.values().removeIf(until -> until <= now));
        FAILED.values().removeIf(Map::isEmpty);
    }

    private static void observe(ServerLevel level, Production production, UUID id, long now) {
        Track track = TRACKS.get(id);
        // A track that was not looked at for a while is of an earlier claim, or of a time when the workshop did not tick
        if (track == null || now - track.seen > 2L * Productions.TICKS_PER_SECOND) {
            track = new Track(now);
            TRACKS.put(id, track);
        }
        track.seen = now;

        if (!(level.getEntity(id) instanceof GolemEntity golem) || !golem.isAlive()) {
            missing(level, production, id, track, now);
            return;
        }
        if (track.missingSince >= 0) {
            track.missingSince = -1;
            track.since = now;
        }

        track.holds = !golem.getPouch().isEmpty();
        Holdings holdings = holdingsOf(production, golem);
        if (!holdings.equals(track.holdings)) {
            track.holdings = holdings;
            track.since = now;
            track.returning = false;
            track.nearest.clear();
        } else if (golem.getMode() == GolemMode.WORK) {
            Optional<BlockPos> target = golem.getBrain().getMemory(MemoryModuleTypeRegistry.WORK_TARGET.value());
            if (target.isPresent()) {
                double distance = Math.sqrt(golem.position().distanceToSqr(Vec3.atCenterOf(target.get())));
                Double nearest = track.nearest.get(target.get());
                if (nearest == null) {
                    track.nearest.put(target.get(), distance);
                } else if (distance < nearest - NEARER) {
                    track.nearest.put(target.get(), distance);
                    track.since = now;
                }
            }
        }

        if (now - track.since >= STALL_TICKS) {
            stall(level, production, golem, track, now);
        }
    }

    private static Holdings holdingsOf(Production production, GolemEntity golem) {
        Optional<Work> work = production.workOf(golem.getUUID());
        return new Holdings(
                work.map(found -> List.of(found.step(), found.start(), found.made(), found.crafts())).orElse(List.of()),
                work.map(found -> found.outputs().stream().map(output -> Held.of(output.item(), output.count())).toList()).orElse(List.of()),
                golem.getPouch().stacks().stream().filter(stack -> !stack.isEmpty()).map(stack -> Held.of(stack, stack.getCount())).toList());
    }

    /**
     * A golem that is not loaded: after {@link Productions#ORPHAN_TICKS} it is lost. What it holds cannot come back to the archives, so a golem with items
     * ends the production, and its pouch is leftovers when it is back.
     */
    private static void missing(ServerLevel level, Production production, UUID golem, Track track, long now) {
        if (track.missingSince < 0) {
            track.missingSince = now;
        }
        if (now - track.missingSince < Productions.ORPHAN_TICKS) {
            return;
        }

        TRACKS.remove(golem);
        MachineBatches.releaseReservations(golem);
        Optional<Work> work = production.workOf(golem);
        boolean holds = work.map(found -> track.holds || found.made() > 0 || !found.outputs().isEmpty()).orElse(false);
        if (holds) {
            Productions.end(level, production.order());
        } else if (work.isPresent()) {
            removeWork(level, production.order(), golem);
        }
    }

    private static void stall(ServerLevel level, Production production, GolemEntity golem, Track track, long now) {
        UUID id = golem.getUUID();
        Optional<Work> work = production.workOf(id);
        if (work.isPresent()) {
            Optional<BlockPos> destination = ProductionFlow.destinationOf(level, golem, production);
            if (destination.isEmpty()) {
                // No reachable place now: the golem waits for missing ingredients or for storage to take returned raws. Waiting is not a failed
                // block, so no mat or container is given up; an empty claim is released and the rest waits without losing its tracked items.
                if (golem.getPouch().isEmpty() && work.get().made() == 0 && work.get().outputs().isEmpty() && work.get().raws().isEmpty()) {
                    removeWork(level, production.order(), id);
                    TRACKS.remove(id);
                } else {
                    track.since = now;
                }
                return;
            }
            giveUpOn(golem, destination.get());
            MachineBatches.releaseReservations(id);
            if (golem.getPouch().isEmpty() && work.get().made() == 0 && work.get().outputs().isEmpty() && work.get().raws().isEmpty()) {
                removeWork(level, production.order(), id);
                TRACKS.remove(id);
            } else if (!track.returning) {
                track.returning = true;
                track.since = now;
                bringBack(level, golem, production, work.get());
                // Turning back is no progress: what the golem holds now is what it has to get rid of
                Workshops.of(level).production(production.order()).ifPresent(changed -> track.holdings = holdingsOf(changed, golem));
            } else {
                TRACKS.remove(id);
                ProductionFlow.loseWork(level, golem);
            }
        } else {
            TRACKS.remove(id);
        }
    }

    /**
     * Turns the work into one that only puts away what the golem holds of the production: its crafts that are not made are free again, and its mat or
     * machine with them. Raw provenance returns to supply storage as far as there is room; raws that cannot return stay tracked on the work and
     * only non-raw intermediates, surplus and targets become outputs for the vessels.
     */
    private static void bringBack(ServerLevel level, GolemEntity golem, Production production, Work work) {
        ProductionFlow.returnRawsToStorage(level, golem, production);
        Production current = Workshops.of(level).production(production.order()).orElse(production);
        Work currentWork = current.workOf(golem.getUUID()).orElse(work);
        List<ItemStack> kinds = new ArrayList<>();
        kinds.add(production.plan().target());
        for (Step step : production.plan().steps()) {
            step.consumes().forEach(amount -> kinds.add(amount.item()));
            step.produces().forEach(amount -> kinds.add(amount.item()));
        }

        List<Amount> held = new ArrayList<>();
        for (ItemStack stack : golem.getPouch().stacks()) {
            if (stack.isEmpty() || kinds.stream().noneMatch(kind -> ItemStack.isSameItemSameComponents(kind, stack))
                    || held.stream().anyMatch(amount -> ItemStack.isSameItemSameComponents(amount.item(), stack))) {
                continue;
            }
            int count = golem.getPouch().count(other -> ItemStack.isSameItemSameComponents(other, stack))
                    - ProductionFlow.rawCount(currentWork, stack);
            if (count > 0) {
                held.add(new Amount(stack.copyWithCount(1), count));
            }
        }

        Work back = new Work(work.golem(), work.mat(), work.step(), work.start(), work.made(), 0, held, currentWork.raws());
        if (ProductionFlow.done(back)) {
            ProductionFlow.finishWork(level, current, back);
        } else {
            Workshops.of(level).putProduction(ProductionFlow.replaceWork(current, back));
        }
    }

    private static void removeWork(ServerLevel level, UUID order, UUID golem) {
        Workshops data = Workshops.of(level);
        data.production(order).ifPresent(production -> data.putProduction(
                production.withWorking(production.working().stream().filter(work -> !work.golem().equals(golem)).toList())));
    }

    private static void giveUpOn(GolemEntity golem, BlockPos pos) {
        MoveToAndInteract.markUnreachable(golem, pos);
        failed(golem, pos);
    }

    /**
     * Remembers for the board that the golem gave up the block.
     */
    public static void failed(GolemEntity golem, BlockPos pos) {
        FAILED.computeIfAbsent(golem.getUUID(), found -> new HashMap<>()).put(pos.immutable(), golem.level().getGameTime() + FAILED_TICKS);
    }

    /**
     * The golem got to the block: it can be reached.
     */
    public static void reached(GolemEntity golem, BlockPos pos) {
        Map<BlockPos, Long> failed = FAILED.get(golem.getUUID());
        if (failed != null) {
            failed.remove(pos);
        }
    }

    /**
     * Whether every golem of the workshop that works gave up every block of a kind the production needs now.
     *
     * @return the state that names the kind, empty if none is out of reach for all
     */
    static Optional<OrderAccounting.State> unreachable(ServerLevel level, Workshop workshop, Production production) {
        List<GolemEntity> golems = OrderAccounting.craftingGolems(level, workshop).stream()
                .filter(golem -> golem.getMode() == GolemMode.WORK).toList();
        if (golems.isEmpty()) {
            return Optional.empty();
        }
        if (archiveUnreachable(level, production, golems)) {
            return Optional.of(OrderAccounting.State.UNREACHABLE_ARCHIVE);
        }
        if (FAILED.isEmpty()) {
            return Optional.empty();
        }

        return switch (production.stage()) {
            case CRAFTING -> {
                Optional<OrderAccounting.State> craft = unreachableCrafting(level, workshop, production, golems);
                if (craft.isPresent()) {
                    yield craft;
                }
                yield !Productions.inStorage(production).isEmpty() && allFailed(golems, sources(level, production))
                        ? Optional.of(OrderAccounting.State.UNREACHABLE_CONTAINER) : Optional.empty();
            }
            case DELIVERING -> allFailed(golems, golems.stream()
                    .flatMap(golem -> ProductionFlow.targetPlaceOf(level, golem, production).stream())
                    .map(CraftContainer::pos).distinct().toList())
                    ? Optional.of(OrderAccounting.State.UNREACHABLE_CONTAINER) : Optional.empty();
            case RETURNING -> Optional.empty();
        };
    }

    private static Optional<OrderAccounting.State> unreachableCrafting(ServerLevel level, Workshop workshop, Production production,
                                                                       List<GolemEntity> golems) {
        // The steps a golem could claim now, and those one holds
        List<Step> ready = Stream.concat(
                        ProductionCrafts.readySteps(production).stream().filter(step -> ProductionCrafts.freeCraft(production, step) >= 0),
                        production.working().stream().map(Work::step))
                .distinct()
                .map(step -> production.plan().steps().get(step))
                .toList();
        if (ready.stream().anyMatch(step -> !step.machine()) && allFailed(golems, workshop.parts().stream()
                .filter(part -> part.kind() == PartKind.MAT && level.isLoaded(part.pos())).map(WorkshopPart::pos).toList())) {
            return Optional.of(OrderAccounting.State.UNREACHABLE_MAT);
        }

        List<BlockPos> machines = new ArrayList<>();
        production.running().forEach(run -> machines.add(run.machine()));
        for (Step step : ready) {
            if (step.machine()) {
                Optional<MachineRecipe> recipe = WorkshopProductions.machineNamed(level, workshop, step.recipe());
                recipe.ifPresent(found -> machines.addAll(MachineBatches.markedAll(level, workshop, found)));
            }
        }
        return allFailed(golems, machines) ? Optional.of(OrderAccounting.State.UNREACHABLE_MACHINE) : Optional.empty();
    }

    /**
     * @return the containers of the storage that hold an item the production still has to collect
     */
    private static List<BlockPos> sources(ServerLevel level, Production production) {
        List<Amount> wanted = Productions.inStorage(production);
        return Productions.suppliesOf(level, production).stream()
                .filter(container -> wanted.stream().anyMatch(amount -> Productions.takeableBy(level, container, amount.item(), production.order()) > 0))
                .map(CraftContainer::pos)
                .toList();
    }

    private static boolean allFailed(List<GolemEntity> golems, Collection<BlockPos> blocks) {
        return !blocks.isEmpty() && blocks.stream().allMatch(pos -> golems.stream().allMatch(golem -> failedBy(golem, pos)));
    }

    private static boolean failedBy(GolemEntity golem, BlockPos pos) {
        Map<BlockPos, Long> failed = FAILED.get(golem.getUUID());
        return failed != null && failed.getOrDefault(pos, 0L) > golem.level().getGameTime();
    }

    /**
     * Whether every wall of the production is out of reach for every working golem: a wall with no standable access spot counts as out of reach,
     * and a wall whose every standable spot every golem gave up is out of reach too.
     */
    private static boolean archiveUnreachable(ServerLevel level, Production production, List<GolemEntity> golems) {
        List<ArchiveWall> walls = Productions.ownedWalls(level, production);
        if (walls.isEmpty()) {
            return false;
        }
        for (ArchiveWall wall : walls) {
            for (GolemEntity golem : golems) {
                for (BlockPos spot : ArchiveAccess.standableSpots(level, golem, wall)) {
                    if (!failedBy(golem, spot)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    /**
     * Forgets everything, when the server stops.
     */
    static void forgetAll() {
        TRACKS.clear();
        FAILED.clear();
    }
}
