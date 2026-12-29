// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftContainer;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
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
import com.klikli_dev.principiamagica.content.golem.workshop.silo.SiloBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The steps a golem takes with a claim: the inputs come out of the silos into its pouch, it crafts from the pouch at its mat, and the results go back
 * into the silos. Each change of items is made in the same step as the change of the record: taking, crafting and putting back.
 * <p>
 * The picks of each craft are those of {@link ProductionCrafts#crafts} for the step, so a craft is always the one the plan made. A golem whose recipe
 * no longer gives the planned results ends its production, see {@link Productions#end}.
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
     * @return the loaded silo of the production that holds the kind, the nearest to the position
     */
    public static Optional<BlockPos> siloHolding(ServerLevel level, Production production, ItemStack kind, GolemEntity golem) {
        return production.silos().stream()
                .filter(pos -> Productions.siloAt(level, pos)
                        .map(silo -> silo.owner().equals(Optional.of(production.order())) && silo.count(kind) > 0).orElse(false))
                .min(Productions.reachableFirst(golem));
    }

    /**
     * Takes from a silo the inputs the golem's pouch lacks, as far as the silo holds them. The items leave the silo into the pouch: the silo is the truth
     * from crafting on, so the record's collected count is not touched.
     */
    public static void takeInputs(ServerLevel level, GolemEntity golem, Production production, BlockPos pos) {
        Optional<SiloBlockEntity> silo = Productions.siloAt(level, pos);
        Optional<Work> work = production.workOf(golem.getUUID());
        if (silo.isEmpty() || work.isEmpty() || !silo.get().owner().equals(Optional.of(production.order()))) {
            return;
        }

        Optional<List<List<ItemStack>>> picks = picksOf(level, golem, production, work.get().step());
        if (picks.isEmpty()) {
            Productions.end(level, production.order());
            return;
        }

        List<List<ItemStack>> crafts = picks.get().subList(work.get().next(), work.get().end());
        for (Amount missing : missingOf(golem, work.get(), crafts)) {
            int want = Math.min(missing.count(), Math.min(golem.getPouch().room(missing.item()), silo.get().count(missing.item())));
            if (want <= 0) {
                continue;
            }
            int taken = silo.get().extract(missing.item(), want);
            if (taken <= 0) {
                continue;
            }
            int stored = golem.getPouch().insert(missing.item().copyWithCount(taken));
            if (stored < taken) {
                silo.get().insert(missing.item().copyWithCount(1), taken - stored);
            }
        }
    }

    /**
     * The result of checking whether the next craft of a work can run right now from the golem's pouch.
     *
     * @param outputs the non-empty outputs the recipe produces
     * @param after   the pouch after removing the craft's inputs and inserting its outputs
     */
    private record NextCraft(List<ItemStack> outputs, CraftPouch after) {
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
        return Optional.of(new NextCraft(outputs.get(), after));
    }

    /**
     * Where the golem with work goes next: the mat while it still has crafts to make and the next craft fits in the pouch right now (even if the pouch
     * already holds results), a silo or target place while it holds results, a silo that holds the inputs its next craft lacks, or empty if it waits.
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
            // A target the order still needs goes to the order's place when one takes it. Without a place the target goes back into a silo, so the
            // golem and its mat are free; the production waits for a place in DELIVERING, see ProductionCrafts.claimDelivery
            if (holdsTarget(production, work) && orderNeeds(level, golem, production)) {
                Optional<BlockPos> place = deliverablePlaceOf(level, golem, production).map(CraftContainer::pos);
                if (place.isPresent()) {
                    return place;
                }
            }
            return Productions.siloWithRoom(level, production, golem);
        }

        Optional<List<List<ItemStack>>> picks = picksOf(level, golem, production, work.step());
        if (picks.isEmpty()) {
            return Optional.empty();
        }

        List<List<ItemStack>> remaining = picks.get().subList(work.next(), work.end());
        List<Amount> missing = missingOf(golem, work, remaining);
        if (!missing.isEmpty()) {
            return siloHolding(level, production, missing.get(0).item(), golem);
        }
        return work.crafts() > 0 ? Optional.of(work.mat()) : Optional.empty();
    }

    /**
     * Whether the golem holds results that have nowhere to go: no place takes them and no loaded silo of the production has room, while every silo
     * is loaded. The planner's silo space holds every result (see {@link ProductionPlanner}), so this does not happen in a sound production. A golem
     * left holding its results would pin its mat for good, so the production ends instead, and the results return as leftovers.
     */
    public static boolean stranded(ServerLevel level, GolemEntity golem, Production production) {
        Optional<Work> work = production.workOf(golem.getUUID());
        return work.isPresent() && !work.get().outputs().isEmpty() && !Productions.hasUnloadedSilo(level, production)
                && destinationOf(level, golem, production).isEmpty();
    }

    /**
     * The place the target goes to now: the place of {@link #targetPlaceOf} when it takes the target. A delivery record takes what the player's order
     * needs; a container takes the target only with room in it, so the order's own container may be full, and then the target waits in a silo.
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
     * {@link CraftPlanning#recordPlace}. Empty if the order is gone or needs nothing more, or no such place is loaded: the target then goes to a silo.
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
     * The golem loses its work: it died or was picked up. A golem with only a claim, nothing made and nothing in hand, just loses the claim, and its
     * range of crafts is free again. Any other work ends its production, see {@link Productions#end}: the production returns what it holds, its
     * inputs and results in the pouch drop or become leftovers, and the order stays with its delivered count.
     */
    public static void loseWork(ServerLevel level, GolemEntity golem) {
        for (Production production : Workshops.of(level).productions()) {
            Optional<Work> work = production.workOf(golem.getUUID());
            if (work.isEmpty()) {
                continue;
            }

            if (work.get().made() == 0 && work.get().outputs().isEmpty() && golem.getPouch().isEmpty()) {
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
     * @return whether the work holds nothing more: no results to put away and no craft left to make
     */
    public static boolean done(Work work) {
        return work.outputs().isEmpty() && work.crafts() == 0;
    }

    /**
     * Crafts the next craft of the work from the pouch: the picks leave the pouch, and the recipe's results enter it. The recipe must give what the plan
     * planned, or the production ends. Nothing changes unless the craft happens.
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
        Work progressed = new Work(work.golem(), work.mat(), work.step(), work.start(), work.made() + 1, work.crafts() - 1, made);
        Workshops.of(level).putProduction(replaceWork(production, progressed));
        return true;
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
     * Puts the results of the made crafts from the pouch into a silo of the production, as far as the silo has room. The results leave the pouch; the
     * silo holds them from then on. A work with no results left and no craft to make is finished.
     */
    public static void depositOutputs(ServerLevel level, GolemEntity golem, Production production, BlockPos pos) {
        Optional<SiloBlockEntity> silo = Productions.siloAt(level, pos);
        Optional<Work> found = production.workOf(golem.getUUID());
        if (silo.isEmpty() || found.isEmpty() || !silo.get().owner().equals(Optional.of(production.order()))) {
            return;
        }

        List<Amount> left = new ArrayList<>();
        for (Amount output : found.get().outputs()) {
            int want = Math.min(output.count(), golem.getPouch().count(stack -> ItemStack.isSameItemSameComponents(stack, output.item())));
            int inserted = want > 0 ? silo.get().insert(output.item(), want) : 0;
            if (inserted > 0) {
                golem.getPouch().removeKind(output.item(), inserted);
            }
            if (output.count() - Math.max(0, inserted) > 0) {
                left.add(new Amount(output.item(), output.count() - Math.max(0, inserted)));
            }
        }

        Optional<Production> current = Workshops.of(level).production(production.order());
        Optional<Work> work = current.flatMap(found2 -> found2.workOf(golem.getUUID()));
        if (current.isEmpty() || work.isEmpty()) {
            return;
        }
        Work updated = work.get().withOutputs(left);
        if (left.isEmpty() && updated.crafts() == 0) {
            finishWork(level, current.get(), updated);
        } else {
            Workshops.of(level).putProduction(replaceWork(current.get(), updated));
        }
    }

    /**
     * The work is done: its crafts are finished, its entry leaves the record, and once every craft of the production is finished, the production returns.
     */
    public static void finishWork(ServerLevel level, Production production, Work work) {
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
        Production done = production.withWorking(working).withFinished(finished);
        if (done.allFinished() && done.working().isEmpty()) {
            done = done.withStage(waitsForPlace(level, done) ? Production.Stage.DELIVERING : Production.Stage.RETURNING);
        }
        Workshops.of(level).putProduction(done);
    }

    /**
     * @return whether the target of the production waits in one of its silos for a place: it is in a loaded silo, and its order still needs it
     */
    public static boolean waitsForPlace(ServerLevel level, Production production) {
        ItemStack target = production.plan().target();
        boolean inSilo = production.silos().stream()
                .anyMatch(pos -> Productions.siloAt(level, pos).map(silo -> silo.count(target) > 0).orElse(false));
        boolean needed = Workshops.of(level).get(production.workshop()).flatMap(workshop -> workshop.order(production.order()))
                .map(order -> order.remaining() > 0).orElse(false);
        return inSilo && needed;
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
