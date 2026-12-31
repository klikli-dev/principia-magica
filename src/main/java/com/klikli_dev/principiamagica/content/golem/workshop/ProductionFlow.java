// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPouch;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Method;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Span;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Step;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveVessel;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWall;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveWalls;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The steps a golem takes with a claim: the inputs a step lacks are fetched into its pouch, intermediates from the order's archives and raws straight
 * from the linked supply containers of storage, it crafts from the pouch at its mat, and the intermediates, surplus and stuck targets go back into the
 * archives. Each change of items is made in the same step as the change of the record: fetching raws also grows the production's fetched ledger, taking
 * from a vessel and crafting and putting results back are atomic with their record changes.
 * <p>
 * Raw items stay reserved in storage until fetched; the reservation is always plan raw minus the fetched ledger, so several golems can never
 * oversubscribe the same raw. A work tracks the raw items it fetched from storage, so an item that is both a raw and a produced intermediate keeps
 * its provenance: only raws go back to storage, while produced intermediates and surplus go into the archives.
 * <p>
 * The picks of each craft are those of {@link ProductionCrafts#crafts} for the step, so a craft is always the one the plan made. A golem whose
 * recipe no longer gives the planned results ends its production, see {@link Productions#end}.
 */
public final class ProductionFlow {

    private ProductionFlow() {
    }

    /**
     * @return the production whose work the golem holds, if one does
     */
    public static Optional<Production> productionOf(ServerLevel level, UUID golem) {
        for (Production production : Workshops.of(level).productions()) {
            if (production.workOf(golem).isPresent()) {
                return Optional.of(production);
            }
        }
        return Optional.empty();
    }

    /**
     * @return the picks of every craft of the step, see {@link ProductionCrafts#crafts}, from the method the golem's workshop makes the step by
     */
    public static Optional<List<List<ItemStack>>> picksOf(ServerLevel level, GolemEntity golem, Production production, int step) {
        return WorkshopBoards.boardWorkshopOf(level, golem)
                .flatMap(workshop -> WorkshopProductions.picksOf(level, workshop, production.plan().steps().get(step)));
    }

    /**
     * @return how many of the kind the golem's pouch holds as inputs: what the pouch holds beyond the results the work has made
     */
    public static int pouchInputs(GolemEntity golem, Work work, ItemStack kind) {
        int results = 0;
        for (Amount output : work.outputs()) {
            if (ItemStack.isSameItemSameComponents(output.item(), kind)) {
                results += output.count();
            }
        }
        return golem.getPouch().count(stack -> ItemStack.isSameItemSameComponents(stack, kind)) - results;
    }

    /**
     * @return the inputs of the given crafts that the pouch lacks, per exact item: the picks counted, minus what the pouch holds
     */
    public static List<Amount> missingOf(GolemEntity golem, Work work, List<List<ItemStack>> crafts) {
        List<Amount> needed = new ArrayList<>();
        for (List<ItemStack> craft : crafts) {
            for (ItemStack pick : craft) {
                addTo(needed, pick);
            }
        }
        List<Amount> missing = new ArrayList<>();
        for (Amount need : needed) {
            int lacks = need.count() - pouchInputs(golem, work, need.item());
            if (lacks > 0) {
                missing.add(new Amount(need.item(), lacks));
            }
        }
        return missing;
    }

    private static void addTo(List<Amount> amounts, ItemStack kind) {
        addCount(amounts, kind, 1);
    }

    /**
     * Adds the count of the kind to the amounts: the kind's entry grows by it, or a new entry is made for it.
     */
    private static void addCount(List<Amount> amounts, ItemStack kind, int count) {
        for (int index = 0; index < amounts.size(); index++) {
            Amount amount = amounts.get(index);
            if (ItemStack.isSameItemSameComponents(amount.item(), kind)) {
                amounts.set(index, new Amount(amount.item(), amount.count() + count));
                return;
            }
        }
        amounts.add(new Amount(kind.copyWithCount(1), count));
    }

    /**
     * @return whether the plan takes the kind as a raw item from storage
     */
    public static boolean isRaw(Production production, ItemStack kind) {
        return production.rawOf(kind) > 0;
    }

    /**
     * @return whether any step of the plan produces the kind
     */
    private static boolean isProduced(Production production, ItemStack kind) {
        for (Step step : production.plan().steps()) {
            for (Amount made : step.produces()) {
                if (ItemStack.isSameItemSameComponents(made.item(), kind)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * @return an access spot of a wall of the production whose owned vessel holds the kind, nearest to the golem and not taken by another golem
     */
    public static Optional<BlockPos> archiveHolding(ServerLevel level, Production production, ItemStack kind, GolemEntity golem) {
        BlockPos best = null;
        for (ArchiveWall wall : Productions.ownedWalls(level, production)) {
            Optional<ArchiveVessel> vessel = ArchiveWalls.vesselOf(level, wall, production.order());
            if (vessel.isEmpty() || vessel.get().count(kind) <= 0) {
                continue;
            }
            for (BlockPos spot : ArchiveAccess.spots(level, golem, wall, true)) {
                if (best == null || Productions.reachableFirst(golem).compare(spot, best) < 0) {
                    best = spot;
                }
                break;
            }
        }
        return Optional.ofNullable(best);
    }

    /**
     * @return the wall of the production accessible from the stand spot, if any
     */
    private static Optional<ArchiveWall> wallAt(ServerLevel level, Production production, BlockPos spot) {
        return ArchiveAccess.wallFor(level, production, spot);
    }

    /**
     * @return the owned vessel of the wall accessible from the stand spot
     */
    private static Optional<ArchiveVessel> vesselAt(ServerLevel level, Production production, BlockPos spot) {
        return wallAt(level, production, spot).flatMap(wall -> ArchiveWalls.vesselOf(level, wall, production.order()));
    }

    /**
     * @return whether a reachable wall vessel of the production currently holds the kind. This is the one predicate for whether the kind is
     * still an intermediate to take from an archive: a spot reserved by another golem still counts as reachable, so the golem waits for the
     * vessel instead of falling back to a raw container.
     */
    private static boolean vesselHas(ServerLevel level, Production production, ItemStack kind, GolemEntity golem) {
        for (ArchiveWall wall : Productions.ownedWalls(level, production)) {
            Optional<ArchiveVessel> vessel = ArchiveWalls.vesselOf(level, wall, production.order());
            if (vessel.isEmpty() || vessel.get().count(kind) <= 0) {
                continue;
            }
            for (BlockPos spot : ArchiveAccess.standableSpots(level, golem, wall)) {
                if (!MoveToAndInteract.isUnreachable(golem, spot)) {
                    return true;
                }
            }
        }
        return false;
    }

    /**
     * Fetches the inputs the golem's current work lacks from the target: from an archive wall of the order intermediates are taken; from a linked
     * supply container raws are taken straight from storage and the fetched ledger is grown in the same step. Never more is taken than the
     * remaining batch needs, the pouch has room for, or the order still reserves.
     *
     * @param pos the stand spot of an archive wall or a supply container the golem stands at
     */
    public static void fetchInputs(ServerLevel level, GolemEntity golem, Production production, BlockPos pos) {
        Optional<Work> work = production.workOf(golem.getUUID());
        if (work.isEmpty()) {
            return;
        }
        Optional<List<List<ItemStack>>> picks = picksOf(level, golem, production, work.get().step());
        if (picks.isEmpty()) {
            Productions.end(level, production.order());
            return;
        }
        if (work.get().crafts() <= 0) {
            return;
        }
        List<List<ItemStack>> remaining = picks.get().subList(work.get().next(), work.get().end());
        List<Amount> missing = missingOf(golem, work.get(), remaining);
        if (missing.isEmpty()) {
            return;
        }

        if (ArchiveAccess.isAccessSpot(level, pos)) {
            fetchFromVessel(level, golem, production, pos, missing);
        } else {
            Optional<CraftContainer> container = Productions.suppliesOf(level, production).stream()
                    .filter(found -> found.pos().equals(pos)).findFirst();
            if (container.isPresent()) {
                fetchFromContainer(level, golem, production, container.get(), missing);
            }
        }
    }

    /**
     * Takes missing intermediates out of the wall vessel at the access spot into the pouch, atomically across all slates of the vessel.
     */
    private static void fetchFromVessel(ServerLevel level, GolemEntity golem, Production production, BlockPos pos, List<Amount> missing) {
        Optional<ArchiveVessel> found = vesselAt(level, production, pos);
        if (found.isEmpty()) {
            return;
        }
        ArchiveVessel vessel = found.get();
        for (Amount lack : missing) {
            ItemStack kind = lack.item();
            int want = Math.min(lack.count(), Math.min(golem.getPouch().room(kind), vessel.count(kind)));
            if (want <= 0) {
                continue;
            }
            try (ArchiveVessel.Transaction transaction = vessel.begin()) {
                int taken = vessel.extract(kind, want);
                if (taken <= 0) {
                    continue;
                }
                int stored = golem.getPouch().insert(kind.copyWithCount(taken));
                if (stored != taken) {
                    if (stored > 0) {
                        golem.getPouch().removeKind(kind, stored);
                    }
                    continue;
                }
                transaction.commit();
            }
        }
    }

    /**
     * Takes missing raws out of one linked supply container into the pouch. The extraction from storage, the pouch insertion and the fetched-ledger
     * update happen together: if any of them fails, nothing moves.
     */
    private static void fetchFromContainer(ServerLevel level, GolemEntity golem, Production production, CraftContainer container, List<Amount> missing) {
        for (Amount lack : missing) {
            ItemStack kind = lack.item();
            Optional<Production> current = Productions.of(level, production.order());
            if (current.isEmpty() || current.get().stage() != Production.Stage.CRAFTING || !isRaw(current.get(), kind)) {
                continue;
            }
            // Intermediates come from the vessels first; a kind that is both raw and intermediate leaves its raw fetch until the reachable vessels
            // are empty
            if (isProduced(current.get(), kind) && vesselHas(level, current.get(), kind, golem)) {
                continue;
            }
            int reserved = current.get().reservedOf(kind);
            int takeable = Productions.takeableBy(level, container, kind, current.get().order());
            int want = Math.min(lack.count(), Math.min(golem.getPouch().room(kind), Math.min(reserved, takeable)));
            if (want <= 0) {
                continue;
            }
            fetchRaw(level, golem, current.get(), container, kind, want);
        }
    }

    /**
     * One atomic raw fetch: extract from the container in a transaction, insert into the pouch, record the fetched count in the production ledger, then
     * commit. Any failure rolls the transaction back and removes what was inserted.
     */
    private static int fetchRaw(ServerLevel level, GolemEntity golem, Production production, CraftContainer container, ItemStack kind, int wanted) {
        try (Transaction transaction = Transaction.openRoot()) {
            ResourceHandler<ItemResource> handler = container.handler();
            int moved = 0;
            for (int slot = 0; slot < handler.size() && moved < wanted; slot++) {
                ItemResource resource = handler.getResource(slot);
                if (!resource.isEmpty() && ItemStack.isSameItemSameComponents(resource.toStack(), kind)) {
                    moved += handler.extract(slot, resource, Math.min(wanted - moved, handler.getAmountAsInt(slot)), transaction);
                }
            }
            if (moved <= 0) {
                return 0;
            }
            int stored = golem.getPouch().insert(kind.copyWithCount(moved));
            if (stored != moved) {
                if (stored > 0) {
                    golem.getPouch().removeKind(kind, stored);
                }
                return 0;
            }
            if (!Productions.recordFetched(level, production.order(), golem.getUUID(), kind, moved)) {
                golem.getPouch().removeKind(kind, moved);
                return 0;
            }
            transaction.commit();
            return moved;
        }
    }

    /**
     * @return a source for the missing inputs: a vessel holding a missing kind first (intermediates), otherwise a supply container holding a missing
     * raw that the order still reserves and that no other production reserves
     */
    private static Optional<BlockPos> fetchTarget(ServerLevel level, GolemEntity golem, Production production, List<Amount> missing) {
        for (Amount lack : missing) {
            ItemStack kind = lack.item();
            if (vesselHas(level, production, kind, golem)) {
                // The vessel holds the kind and can be reached: wait for an available spot when all are reserved instead of trying a raw
                // container, where fetchFromContainer would refuse the fetch for the same reason.
                Optional<BlockPos> vessel = archiveHolding(level, production, kind, golem)
                        .filter(pos -> !MoveToAndInteract.isUnreachable(golem, pos));
                if (vessel.isPresent()) {
                    return vessel;
                }
                continue;
            }
            if (!isRaw(production, kind) || production.reservedOf(kind) <= 0) {
                continue;
            }
            Optional<CraftContainer> container = Productions.suppliesOf(level, production).stream()
                    .filter(found -> Productions.takeableBy(level, found, kind, production.order()) > 0)
                    .filter(found -> !MoveToAndInteract.isUnreachable(golem, found.pos()))
                    .min(Comparator.comparing(found -> found.pos(), Productions.reachableFirst(golem)));
            if (container.isPresent()) {
                return Optional.of(container.get().pos());
            }
        }
        return Optional.empty();
    }

    /**
     * The result of checking whether the next craft of a work can run right now from the golem's pouch.
     *
     * @param pick    the inputs the craft takes out of the pouch
     * @param outputs the non-empty outputs the recipe produces
     * @param after   the pouch after removing the craft's inputs and inserting its outputs
     */
    private record NextCraft(List<ItemStack> pick, List<ItemStack> outputs, CraftPouch after) {
    }

    /**
     * Checks whether the next craft of the work can run right now: the pouch holds its inputs (excluding this work's outputs, see {@link #missingOf}),
     * the recipe still resolves and matches the step's planned outputs, and the outputs fit into the pouch after the inputs are removed.
     * Shared by {@link #destinationOf} and {@link #craftOnce} so they never disagree.
     *
     * @param endOnInvalid if true, ends the production when the method/picks or recipe outputs are no longer valid
     */
    private static Optional<NextCraft> nextCraft(ServerLevel level, GolemEntity golem, Production production, Work work, boolean endOnInvalid) {
        if (work.crafts() <= 0) {
            return Optional.empty();
        }
        Optional<Method> method = WorkshopBoards.boardWorkshopOf(level, golem)
                .flatMap(workshop -> WorkshopProductions.methodNamed(level, workshop, production.plan().steps().get(work.step()).recipe()));
        Optional<List<List<ItemStack>>> picks = picksOf(level, golem, production, work.step());
        if (method.isEmpty() || picks.isEmpty()) {
            if (endOnInvalid) {
                Productions.end(level, production.order());
            }
            return Optional.empty();
        }

        List<ItemStack> pick = picks.get().get(work.next());
        if (!missingOf(golem, work, List.of(pick)).isEmpty()) {
            return Optional.empty();
        }

        Optional<List<ItemStack>> outputs = method.get().crafting().apply(pick);
        if (outputs.isEmpty() || outputs.get().isEmpty() || !plannedOutputs(production.plan().steps().get(work.step()), outputs.get())) {
            if (endOnInvalid) {
                Productions.end(level, production.order());
            }
            return Optional.empty();
        }

        CraftPouch after = golem.getPouch().copy();
        for (ItemStack taken : pick) {
            after.removeKind(taken, 1);
        }
        for (ItemStack output : outputs.get()) {
            if (!output.isEmpty() && after.insert(output.copy()) < output.getCount()) {
                return Optional.empty();
            }
        }
        return Optional.of(new NextCraft(pick, outputs.get(), after));
    }

    /**
     * Where the golem with work goes next: the mat while it still has crafts to make and the next craft fits in the pouch right now (even if the pouch
     * already holds results), a vessel or target place while it holds results, an archive holding a missing intermediate or a supply container holding a
     * missing reserved raw, or empty if it waits.
     */
    public static Optional<BlockPos> destinationOf(ServerLevel level, GolemEntity golem, Production production) {
        TickCost.count(TickCost.Work.DESTINATION, golem.getUUID());
        Optional<Work> found = production.workOf(golem.getUUID());
        if (found.isEmpty()) {
            return Optional.empty();
        }

        Work work = found.get();
        if (work.crafts() > 0 && !ProductionMachines.machineStep(production, work)
                && nextCraft(level, golem, production, work, false).isPresent()) {
            return Optional.of(work.mat());
        }
        if (!work.outputs().isEmpty()) {
            // A target the order still needs goes to the order's place when one takes it. Without a place the target goes back into an archive, so the
            // golem and its mat are free; the production waits for a place in DELIVERING, see ProductionCrafts.claimDelivery
            if (holdsTarget(production, work) && orderNeeds(level, golem, production)) {
                Optional<BlockPos> place = deliverablePlaceOf(level, golem, production).map(CraftContainer::pos);
                if (place.isPresent()) {
                    return place;
                }
            }
            return Productions.archiveWithRoom(level, production, golem, work.outputs());
        }
        if (work.crafts() == 0) {
            if (!work.raws().isEmpty()) {
                return rawReturnTarget(level, golem, production, work);
            }
            return Optional.empty();
        }

        Optional<List<List<ItemStack>>> picks = picksOf(level, golem, production, work.step());
        if (picks.isEmpty()) {
            return Optional.empty();
        }

        List<List<ItemStack>> remaining = picks.get().subList(work.next(), work.end());
        List<Amount> missing = missingOf(golem, work, remaining);
        if (!missing.isEmpty()) {
            Optional<BlockPos> target = fetchTarget(level, golem, production, missing);
            if (target.isPresent()) {
                return target;
            }
            // Nothing can supply the missing inputs now: wait and report the missing ingredients rather than walk to the mat and have the stall
            // logic blame the mat.
            return Optional.empty();
        }
        return Optional.of(work.mat());
    }

    /**
     * @return the reachable supply container that can take the work's remaining raws best, if one has room for any of them
     */
    private static Optional<BlockPos> rawReturnTarget(ServerLevel level, GolemEntity golem, Production production, Work work) {
        return Productions.suppliesOf(level, production).stream()
                .filter(container -> !MoveToAndInteract.isUnreachable(golem, container.pos()))
                .filter(container -> bestRawTier(level, container, work) != CraftPlanning.NO_TIER)
                .min(Comparator.<CraftContainer>comparingInt(container -> bestRawTier(level, container, work))
                        .thenComparing(container -> container.pos(), Productions.reachableFirst(golem)))
                .map(CraftContainer::pos);
    }

    private static int bestRawTier(ServerLevel level, CraftContainer container, Work work) {
        int best = CraftPlanning.NO_TIER;
        for (Amount raw : work.raws()) {
            if (raw.count() > 0) {
                best = Math.min(best, CraftPlanning.returnTier(level, container, raw.item()));
            }
        }
        return best;
    }

    /**
     * Whether the golem holds results that have nowhere to go: no place takes them and no loaded wall of the production has room, while every slate
     * is loaded. Spots that are reserved by another golem or unreachable only make the golem wait; only a true lack of room in the order's slates
     * strands it. The planner's slot space holds every result (see {@link ProductionPlanner}), so this does not happen in a sound production. A
     * golem left holding its results would pin its mat for good, so the production ends instead, and the results return as leftovers.
     */
    public static boolean stranded(ServerLevel level, GolemEntity golem, Production production) {
        Optional<Work> work = production.workOf(golem.getUUID());
        if (work.isEmpty() || work.get().outputs().isEmpty() || Productions.hasUnavailableArchive(level, production)) {
            return false;
        }
        if (holdsTarget(production, work.get()) && orderNeeds(level, golem, production)
                && deliverablePlaceOf(level, golem, production).isPresent()) {
            return false;
        }
        return !Productions.archiveHasRoomForAny(level, production, work.get().outputs());
    }

    /**
     * The place the target goes to now: the place of {@link #targetPlaceOf} when it takes the target. A delivery record takes what the player's order
     * needs; a container takes the target only with room in it, so the order's own container may be full, and then the target waits in an archive.
     *
     * @return the place, if it takes the target now; empty otherwise
     */
    public static Optional<CraftContainer> deliverablePlaceOf(ServerLevel level, GolemEntity golem, Production production) {
        return targetPlaceOf(level, golem, production)
                .filter(place -> !MoveToAndInteract.isUnreachable(golem, place.pos()))
                .filter(place -> toPlayer(level, golem, production) || CraftPlanning.hasRoom(place, production.plan().target()));
    }

    /**
     * @return whether the order of the production is a player's order, whose target goes to a delivery record, see {@link Order#toPlayer}
     */
    private static boolean toPlayer(ServerLevel level, GolemEntity golem, Production production) {
        return WorkshopBoards.boardWorkshopOf(level, golem).flatMap(workshop -> workshop.order(production.order())).map(Order::toPlayer).orElse(false);
    }

    /**
     * @return whether the order of the production still needs items: it is in the workshop and not yet delivered in full
     */
    static boolean orderNeeds(ServerLevel level, GolemEntity golem, Production production) {
        return WorkshopBoards.boardWorkshopOf(level, golem).flatMap(workshop -> workshop.order(production.order()))
                .map(order -> order.remaining() > 0).orElse(false);
    }

    /**
     * @return whether the work's results include the target of the production
     */
    static boolean holdsTarget(Production production, Work work) {
        ItemStack target = production.plan().target();
        return work.outputs().stream().anyMatch(output -> ItemStack.isSameItemSameComponents(output.item(), target));
    }

    /**
     * The place a target goes to: the order's own container, or its delivery record's place, see {@link CraftPlanning#deliveryFor} and
     * {@link CraftPlanning#recordPlace}. Empty if the order is gone or needs nothing more, or no such place is loaded: the target then goes to an archive.
     * A stock order delivers to the container that keeps its target, while it keeps it, see {@link StockProductions#placeOf}.
     */
    public static Optional<CraftContainer> targetPlaceOf(ServerLevel level, GolemEntity golem, Production production) {
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        Optional<Order> order = workshop.flatMap(found -> found.order(production.order()));
        Optional<Workplace> place = golem.getWorkplace(level);
        if (workshop.isEmpty() || order.isEmpty() || order.get().remaining() <= 0 || place.isEmpty()) {
            return Optional.empty();
        }

        StorageIndex index = new StorageIndex(level, place.get());
        Optional<StockOrder> stock = workshop.get().stock().filter(found -> found.order().id().equals(production.order()));
        if (stock.isPresent()) {
            return StockProductions.placeOf(index, workshop.get(), stock.get(), golem.blockPosition());
        }
        Optional<BlockPos> delivery = workshop.get().settings().delivery();
        if (order.get().toPlayer()) {
            return CraftPlanning.recordPlace(index, golem, order.get(), delivery);
        }
        return CraftPlanning.deliveryFor(index, golem, order.get(), delivery, production.plan().target());
    }

    /**
     * Delivers the target results the golem holds to the order, at the order's place, never more than the order still needs. A container takes them
     * into its slots, a delivery record takes them into the record. The order's delivered count rises by what was delivered, see
     * {@link OrderAccounting#recordDelivery}. Nothing changes unless the golem stands at the place.
     *
     * @return whether the golem stood at the order's place with target results to deliver
     */
    public static boolean deliverTarget(ServerLevel level, GolemEntity golem, Production production, BlockPos pos) {
        Optional<Work> found = production.workOf(golem.getUUID());
        if (found.isEmpty() || !holdsTarget(production, found.get())) {
            return false;
        }

        Optional<CraftContainer> place = targetPlaceOf(level, golem, production);
        if (place.isEmpty() || !place.get().pos().equals(pos)) {
            return false;
        }

        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        Optional<Order> order = workshop.flatMap(found2 -> found2.order(production.order()));
        if (workshop.isEmpty() || order.isEmpty()) {
            return false;
        }

        ItemStack target = production.plan().target();
        int limit = order.get().remaining();
        int moved;
        if (order.get().toPlayer()) {
            int count = Math.min(limit, golem.getPouch().count(stack -> ItemStack.isSameItemSameComponents(stack, target)));
            // deposit returns the items that did not fit, which stay in the pouch: what moved is the rest
            int left = count > 0 ? DeliveryRecords.deposit(level, workshop.get().id(), order.get().placedBy().orElseThrow(), order.get().id(),
                    target.copyWithCount(count)) : 0;
            moved = count - left;
            golem.getPouch().removeKind(target, moved);
        } else {
            // Only a place the player chose ignores its seal, as for a single-step run, see CraftPlanning.deliverRun. A stock order, and an order
            // without a chosen place, keep the seal rule at the moment of delivery
            boolean sealed = workshop.get().stock().filter(stock -> stock.order().id().equals(production.order())).isPresent()
                    || order.get().target().isEmpty() && workshop.get().settings().delivery().isEmpty();
            moved = CraftPlanning.deliverInto(level, place.get(), golem.getPouch(), target, limit, sealed);
        }

        if (moved > 0) {
            OrderAccounting.recordDelivery(level, workshop.get().id(), order.get().id(), moved);
            Optional<Production> current = Workshops.of(level).production(production.order());
            Optional<Work> work = current.flatMap(now -> now.workOf(golem.getUUID()));
            if (current.isPresent() && work.isPresent()) {
                Work updated = work.get().withOutputs(subtract(work.get().outputs(), target, moved));
                if (done(updated)) {
                    finishWork(level, current.get(), updated);
                } else {
                    Workshops.of(level).putProduction(replaceWork(current.get(), updated));
                }
            }
        }
        return true;
    }

    /**
     * The golem loses its work: it died or was picked up. A golem with no made craft, no results and an empty pouch just loses the work, and its
     * range of crafts is free again. Any other work ends its production, see {@link Productions#end}: the production returns what it holds, its
     * inputs and results in the pouch drop or become leftovers, and the order stays with its delivered count.
     */
    public static void loseWork(ServerLevel level, GolemEntity golem) {
        for (Production production : Workshops.of(level).productions()) {
            Optional<Work> work = production.workOf(golem.getUUID());
            if (work.isEmpty()) {
                continue;
            }

            if (work.get().made() == 0 && work.get().outputs().isEmpty() && work.get().raws().isEmpty() && golem.getPouch().isEmpty()) {
                List<Work> working = new ArrayList<>();
                for (Work other : production.working()) {
                    if (!other.golem().equals(golem.getUUID())) {
                        working.add(other);
                    }
                }
                Workshops.of(level).putProduction(production.withWorking(working));
            } else {
                Productions.end(level, production.order());
            }
            return;
        }
    }

    /**
     * Returns the raw items the work still holds to the linked supply containers of the storage, where the best home takes them, see
     * {@link CraftPlanning#returnToStorage}. Deposit-only containers never take them, and the fetched ledger and work raw account drop only by what
     * really entered a supply container. Used when a machine claim is given up, a stalled golem brings its work back, and a golem returns the raws it
     * no longer needs.
     */
    static int returnRawsToStorage(ServerLevel level, GolemEntity golem, Production production) {
        return returnRawsToStorage(level, golem, production, Optional.empty());
    }

    /**
     * Returns raws into the supply container at the position, or into any supply container when no position is given.
     */
    public static int returnRawsAt(ServerLevel level, GolemEntity golem, Production production, BlockPos pos) {
        return returnRawsToStorage(level, golem, production, Optional.of(pos));
    }

    private static int returnRawsToStorage(ServerLevel level, GolemEntity golem, Production production, Optional<BlockPos> onlyAt) {
        Optional<Production> found = Productions.of(level, production.order());
        if (found.isEmpty()) {
            return 0;
        }
        Optional<Work> work = found.get().workOf(golem.getUUID());
        if (work.isEmpty() || work.get().raws().isEmpty()) {
            return 0;
        }
        List<CraftContainer> containers = Productions.suppliesOf(level, found.get()).stream()
                .filter(container -> onlyAt.map(pos -> pos.equals(container.pos())).orElse(true))
                .toList();
        if (containers.isEmpty()) {
            return 0;
        }
        int moved = 0;
        for (Amount raw : work.get().raws()) {
            int count = raw.count();
            if (count <= 0) {
                continue;
            }
            int inserted = CraftPlanning.returnToStorage(level, containers, raw.item().copyWithCount(count));
            if (inserted <= 0) {
                continue;
            }
            int recorded = Productions.recordReturned(level, production.order(), golem.getUUID(), raw.item(), inserted);
            if (recorded < inserted) {
                // The record keeps its balance rule; never credit more than the ledger and work account took back
                inserted = recorded;
            }
            if (inserted > 0) {
                golem.getPouch().removeKind(raw.item(), inserted);
                moved += inserted;
            }
        }
        return moved;
    }

    /**
     * @return the raw account after consuming the given items, raw provenance first: a kind's raw count drops by what the craft takes of it
     */
    static List<Amount> consumeRaws(List<Amount> raws, List<ItemStack> consumed) {
        List<Amount> left = raws;
        for (ItemStack item : consumed) {
            if (countOf(left, item) > 0) {
                left = subtract(left, item, 1);
            }
        }
        return left;
    }

    /**
     * @return how many of the kind the work holds as raw provenance
     */
    static int rawCount(Work work, ItemStack kind) {
        return countOf(work.raws(), kind);
    }

    /**
     * @return the amounts with the count of the kind taken away, the kind's entry dropped when nothing is left of it
     */
    static List<Amount> subtract(List<Amount> amounts, ItemStack kind, int count) {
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
     * @return whether the work holds nothing more: no results to put away, no raw to return and no craft left to make
     */
    public static boolean done(Work work) {
        return work.outputs().isEmpty() && work.raws().isEmpty() && work.crafts() == 0;
    }

    /**
     * Crafts the next craft of the work from the pouch: the picks leave the pouch, and the recipe's results enter it. The recipe must give what the plan
     * planned, or the production ends. Nothing changes unless the craft happens.
     * <p>
     * When this was the last craft of a hand-crafted step and the pouch already holds all inputs of a ready next hand-crafted step of the same order,
     * the work chains straight into that step at the same mat, with the finished span and the new work saved atomically; otherwise it deposits as
     * usual.
     *
     * @return whether the craft happened
     */
    public static boolean craftOnce(ServerLevel level, GolemEntity golem, Production production) {
        Optional<Work> found = production.workOf(golem.getUUID());
        if (found.isEmpty()) {
            return false;
        }

        Work work = found.get();
        Optional<NextCraft> next = nextCraft(level, golem, production, work, true);
        if (next.isEmpty()) {
            return false;
        }

        golem.getPouch().replaceWith(next.get().after());

        List<Amount> made = new ArrayList<>(work.outputs());
        for (ItemStack output : next.get().outputs()) {
            if (!output.isEmpty()) {
                addCount(made, output, output.getCount());
            }
        }
        List<Amount> raws = consumeRaws(work.raws(), next.get().pick());
        Work progressed = new Work(work.golem(), work.mat(), work.step(), work.start(), work.made() + 1, work.crafts() - 1, made, raws);
        Production afterCraft = replaceWork(production, progressed);
        if (progressed.crafts() == 0 && !ProductionMachines.machineStep(production, progressed)) {
            Production finishedStep = withStepFinished(afterCraft, progressed);
            Optional<Production> chained = chain(level, golem, finishedStep, progressed);
            Workshops.of(level).putProduction(chained.orElse(afterCraft));
        } else {
            Workshops.of(level).putProduction(afterCraft);
        }
        return true;
    }

    /**
     * Tries to chain a finished hand-crafted step into a ready next hand-crafted step of the same order whose inputs fit the golem's pouch right now.
     * The finished step's span is already recorded in {@code base} and its work removed. Only chains when the accounting stays exact: every pouch
     * stack is either consumed as an input of the new work's batch or carried as an explicit output of that work, and no raw would end up as an
     * output that could be deposited into a vessel. The new work is checked against {@link Production#problem()} before it is used.
     */
    private static Optional<Production> chain(ServerLevel level, GolemEntity golem, Production base, Work finishedWork) {
        List<ItemStack> pouchKinds = new ArrayList<>();
        List<Integer> pouchCounts = new ArrayList<>();
        for (ItemStack stack : golem.getPouch().stacks()) {
            if (stack.isEmpty()) {
                continue;
            }
            boolean found = false;
            for (int index = 0; index < pouchKinds.size(); index++) {
                if (ItemStack.isSameItemSameComponents(pouchKinds.get(index), stack)) {
                    pouchCounts.set(index, pouchCounts.get(index) + stack.getCount());
                    found = true;
                    break;
                }
            }
            if (!found) {
                pouchKinds.add(stack.copyWithCount(1));
                pouchCounts.add(stack.getCount());
            }
        }
        if (pouchKinds.isEmpty()) {
            return Optional.empty();
        }

        for (int step : ProductionCrafts.readySteps(base)) {
            if (base.plan().steps().get(step).machine()) {
                continue;
            }
            int start = ProductionCrafts.freeCraft(base, step);
            if (start < 0) {
                continue;
            }
            Optional<List<List<ItemStack>>> picks = picksOf(level, golem, base, step);
            if (picks.isEmpty()) {
                continue;
            }
            int most = Math.min(ProductionCrafts.freeRun(base, step, start), ProductionCrafts.BATCH);
            for (int count = most; count >= 1; count--) {
                List<Amount> needed = new ArrayList<>();
                for (int craft = start; craft < start + count; craft++) {
                    for (ItemStack pick : picks.get().get(craft)) {
                        addTo(needed, pick);
                    }
                }
                if (!pouchCovers(pouchKinds, pouchCounts, needed)) {
                    continue;
                }

                List<Amount> extra = new ArrayList<>();
                boolean rawExtra = false;
                for (int index = 0; index < pouchKinds.size(); index++) {
                    ItemStack kind = pouchKinds.get(index);
                    int inBatch = countOf(needed, kind);
                    int left = pouchCounts.get(index) - inBatch;
                    if (left <= 0) {
                        continue;
                    }
                    // Raw provenance beyond what the new batch takes must not become an output that could go into a vessel
                    if (rawCount(finishedWork, kind) > inBatch) {
                        rawExtra = true;
                        break;
                    }
                    extra.add(new Amount(kind, left));
                }
                if (rawExtra) {
                    break;
                }

                Work next = new Work(golem.getUUID(), finishedWork.mat(), step, start, 0, count, extra, finishedWork.raws());
                List<Work> working = new ArrayList<>(base.working());
                working.add(next);
                Production chained = base.withWorking(working);
                if (chained.problem().isEmpty()) {
                    return Optional.of(chained);
                }
            }
        }
        return Optional.empty();
    }

    private static boolean pouchCovers(List<ItemStack> kinds, List<Integer> counts, List<Amount> needed) {
        for (Amount need : needed) {
            int have = 0;
            for (int index = 0; index < kinds.size(); index++) {
                if (ItemStack.isSameItemSameComponents(kinds.get(index), need.item())) {
                    have = counts.get(index);
                    break;
                }
            }
            if (have < need.count()) {
                return false;
            }
        }
        return true;
    }

    private static int countOf(List<Amount> amounts, ItemStack kind) {
        int count = 0;
        for (Amount amount : amounts) {
            if (ItemStack.isSameItemSameComponents(amount.item(), kind)) {
                count += amount.count();
            }
        }
        return count;
    }

    /**
     * @return whether every result of the craft is a result the step plans: its kinds are among the step's produced kinds
     */
    private static boolean plannedOutputs(Step step, List<ItemStack> outputs) {
        for (ItemStack output : outputs) {
            if (output.isEmpty()) {
                continue;
            }
            boolean planned = step.produces().stream().anyMatch(made -> ItemStack.isSameItemSameComponents(made.item(), output));
            if (!planned) {
                return false;
            }
        }
        return true;
    }

    /**
     * Puts the results of the made crafts from the pouch into the wall vessel at the access spot of the production, as far as the vessel has room.
     * The results leave the pouch; the slates of the wall hold them from then on. A work with no results left and no craft to make is finished.
     */
    public static void depositOutputs(ServerLevel level, GolemEntity golem, Production production, BlockPos pos) {
        Optional<ArchiveVessel> vessel = vesselAt(level, production, pos);
        Optional<Work> found = production.workOf(golem.getUUID());
        if (vessel.isEmpty() || found.isEmpty()) {
            return;
        }

        List<Amount> left = new ArrayList<>();
        for (Amount output : found.get().outputs()) {
            int want = Math.min(output.count(), golem.getPouch().count(stack -> ItemStack.isSameItemSameComponents(stack, output.item())));
            int inserted = want > 0 ? vessel.get().insert(output.item(), want) : 0;
            if (inserted > 0) {
                golem.getPouch().removeKind(output.item(), inserted);
            }
            if (output.count() - inserted > 0) {
                left.add(new Amount(output.item(), output.count() - inserted));
            }
        }

        Optional<Production> current = Workshops.of(level).production(production.order());
        Optional<Work> work = current.flatMap(found2 -> found2.workOf(golem.getUUID()));
        if (current.isEmpty() || work.isEmpty()) {
            return;
        }
        Work updated = work.get().withOutputs(left);
        if (done(updated)) {
            finishWork(level, current.get(), updated);
        } else {
            Workshops.of(level).putProduction(replaceWork(current.get(), updated));
        }
    }

    /**
     * The production with the given work's finished span recorded and that work removed.
     */
    private static Production withStepFinished(Production production, Work work) {
        List<Work> working = new ArrayList<>();
        for (Work other : production.working()) {
            if (!other.golem().equals(work.golem())) {
                working.add(other);
            }
        }
        List<Span> finished = new ArrayList<>(production.finished());
        if (work.made() > 0) {
            finished.add(new Span(work.step(), work.start(), work.made()));
        }
        return production.withWorking(working).withFinished(finished);
    }

    /**
     * The work is done: its crafts are finished, its entry leaves the record, and once every craft of the production is finished, the production returns.
     * Raws still in the pouch stay tracked by a work that only returns them to supply storage, so the fetched ledger drops when they are really back.
     */
    public static void finishWork(ServerLevel level, Production production, Work work) {
        if (!work.raws().isEmpty() && work.crafts() == 0) {
            Production withSpan = withStepFinished(production, work);
            Work returning = new Work(work.golem(), work.mat(), work.step(), work.start(), 0, 0, List.of(), work.raws());
            List<Work> working = new ArrayList<>(withSpan.working());
            working.add(returning);
            Workshops.of(level).putProduction(withSpan.withWorking(working));
            return;
        }
        Production done = withStepFinished(production, work);
        if (done.allFinished() && done.working().isEmpty()) {
            done = done.withStage(waitsForPlace(level, done) ? Production.Stage.DELIVERING : Production.Stage.RETURNING);
        }
        Workshops.of(level).putProduction(done);
    }

    /**
     * @return whether the target of the production waits in one of its walls for a place: it is in a loaded slate of a wall, and its order still
     * needs it
     */
    public static boolean waitsForPlace(ServerLevel level, Production production) {
        ItemStack target = production.plan().target();
        boolean inArchive = false;
        for (ArchiveWall wall : Productions.ownedWalls(level, production)) {
            Optional<ArchiveVessel> vessel = ArchiveWalls.vesselOf(level, wall, production.order());
            if (vessel.isPresent() && vessel.get().count(target) > 0) {
                inArchive = true;
                break;
            }
        }
        if (!inArchive) {
            for (BlockPos pos : production.slates()) {
                if (Productions.slateAt(level, pos).map(slate -> slate.count(target) > 0).orElse(false)) {
                    inArchive = true;
                    break;
                }
            }
        }
        boolean needed = Workshops.of(level).get(production.workshop()).flatMap(workshop -> workshop.order(production.order()))
                .map(order -> order.remaining() > 0).orElse(false);
        return inArchive && needed;
    }

    /**
     * @return the production with the work replaced, the work of the same golem
     */
    static Production replaceWork(Production production, Work updated) {
        List<Work> working = new ArrayList<>();
        for (Work other : production.working()) {
            working.add(other.golem().equals(updated.golem()) ? updated : other);
        }
        return production.withWorking(working);
    }
}
