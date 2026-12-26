// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftClaim;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftingJob;
import com.klikli_dev.principiamagica.content.golem.job.crafting.StorageIndex;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Amount;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Step;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Util;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * The accounting of a workshop's orders: how much of each order is delivered, how much the golems claim for it, and what is still free to start.
 * <p>
 * The invariant, asserted by the gametests after every step of a run:
 * <pre>
 * 0 &lt;= delivered &lt;= amount, and delivered + claimed &lt;= amount
 * </pre>
 * where {@code claimed} is the sum of the claims of all golems of the workshop's storage for the order. A claim is what a run still owes: the
 * results of its crafts left plus the results in its pouch, see {@link com.klikli_dev.principiamagica.content.golem.job.crafting.CraftRun#remaining}.
 * <p>
 * {@code delivered} rises only by what a container really accepted, and a claim falls by the same amount when its pouch hands those results over, so
 * the sum does not change while a run delivers. A run starts only with the free amount: {@code amount - delivered - claimed}. The amount is a whole
 * number of crafts, so a run never owes a part of a craft.
 */
public final class OrderAccounting {

    /**
     * What the order is doing now, as the board shows it. The reason is the translation key of the state, see {@link #reasonKey}.
     */
    public enum State {
        /** Every item of the order went into its target. */
        FINISHED,
        /** A golem of the workshop is crafting or delivering for it. */
        IN_PROGRESS,
        /** No golem of the workshop is loaded, so nothing can be crafted. */
        NO_GOLEM,
        /** The golems have no storage links, so the results have nowhere to go. */
        NO_STORAGE,
        /** No loaded golem's tablet, nor a tablet on the workshop's shelves, makes the item. */
        NO_RECIPE,
        /** The order's target, or the workshop's delivery, names a container that is not linked to the workshop. */
        NO_TARGET,
        /** Delivery is automatic and no linked container takes the item. */
        NO_ACCEPTOR,
        /** The order's target, or the workshop's delivery, is linked but its chunk is not loaded, so it cannot be reached now. */
        UNREACHABLE,
        /** The delivery container is there but has no room for the item. */
        NO_ROOM,
        /** The golems lack ingredients for the next crafts: the missing items and amounts are listed with the state. */
        WAITING_INGREDIENTS,
        /** Waiting for a golem to start a run for it. */
        QUEUED,
        /** The golems make the steps of its production at the work mats: its progress is the crafts finished of all its crafts. */
        CRAFTING,
        /** A step of its production is ready to craft, but every work mat of the workshop is held: the order waits for a mat. */
        WAITING_MAT,
        /** The order can only be made in a machine, and no machine of the kind is marked in the workshop. Ordering is allowed; the order waits for one. */
        NO_MACHINE,
        /** The order can only be made in a machine, and a machine of the kind is marked, but none is free now: each is busy, reserved or full. */
        WAITING_MACHINE,
        /** A machine batch of the order runs, and its machine has fuel. Not an error. */
        PROCESSING,
        /** A machine batch of the order is stuck: no new output within its time limit while its machine is loaded. */
        MACHINE_STUCK,
        /** A machine batch of the order waits for fuel: its machine is not lit and holds no fuel. */
        WAITING_FUEL,
        /**
         * The workshop is asleep: part of it is not loaded, so the order cannot be checked now, and it goes on when the parts load. Shown instead of
         * any alarm, see {@link #stateOf}. Appended, so the ordinals of the states above are unchanged.
         */
        ASLEEP,
        /** An order to the player: its items are being made or fetched, and they collect in its delivery record. Not an error. */
        COLLECTING,
        /** A delivery record is carried to the player by a courier. Appended with the record stages, see {@link DeliveryRecord.Stage#ON_THE_WAY}. */
        ON_THE_WAY,
        /** A delivery record is complete and waits for the player to take it, at an order board or in the pickup chest. Not an error. */
        WAITING_PICKUP,
        /** A cancelled order's production gives its items back to the storage. Its row stays until they are back; storage full is said on the row. */
        RETURNING,
        /** No golem that works gets to a work mat the production needs, see {@link ProductionStall}. Appended, like the three below. */
        UNREACHABLE_MAT,
        /** No golem that works gets to a machine the production needs. */
        UNREACHABLE_MACHINE,
        /** No golem that works gets to the silos of the production. */
        UNREACHABLE_SILO,
        /** No golem that works gets to a container the production takes from or delivers to. */
        UNREACHABLE_CONTAINER,
        /** The golems could craft the missing items in steps, but no work mat of the workshop is loaded. Appended, like the three below. */
        NEEDS_MAT,
        /** A production for the order waits for a free planning place. */
        WAITING_PLACE,
        /** The empty silos do not hold the plan of the order's production. */
        WAITING_SILO_SPACE,
        /** The plan of the order's production is beyond the planner's bounds. */
        PLAN_TOO_LARGE,
        /** The golems could craft the missing items in steps, but the workshop lost its silo. Appended. */
        NEEDS_SILO;

        /**
         * The state on the wire, by its ordinal. An ordinal that is no state is rejected with a {@link DecoderException}, so a bad packet fails to decode
         * instead of showing another state.
         */
        public static final StreamCodec<ByteBuf, State> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(ordinal -> ofOrdinal(ordinal, values()), State::ordinal);

        private static State ofOrdinal(int ordinal, State[] states) {
            if (ordinal < 0 || ordinal >= states.length) {
                throw new DecoderException("No order state " + ordinal);
            }
            return states[ordinal];
        }
    }

    private OrderAccounting() {
    }

    /**
     * @return the translation key of the state's reason, shown on the board
     */
    public static String reasonKey(State state) {
        return "message.principiamagica.workshop.order." + state.name().toLowerCase(Locale.ROOT);
    }

    /**
     * What a waiting order lacks, to tell the player: the raw items when the golems found them missing for a production, else the ingredients of
     * the item's own recipe.
     */
    static List<CraftPlanning.Ingredient> shortage(WorkshopLookups lookups, Workshop workshop, Order order) {
        List<Amount> lacking = Productions.lackingOf(order.id());
        if (lacking.isEmpty()) {
            return missing(lookups, workshop, order);
        }
        return lacking.stream()
                .map(amount -> new CraftPlanning.Ingredient(amount.item().copyWithCount(1), amount.count(), 0, 0))
                .toList();
    }

    /**
     * @return how many of the order's results the golems of the workshop's storage claim right now, in all their runs
     */
    public static int claimed(ServerLevel level, Workshop workshop, UUID order) {
        // A machine batch claims its results from the moment the golem handed its crafts over, see MachineBatches
        int total = MachineBatches.claimedForOrder(level, workshop.id(), order);
        Optional<UUID> storage = WorkshopBoards.liveStorage(level, workshop);
        if (storage.isEmpty()) {
            return total;
        }

        for (Map.Entry<UUID, CraftClaim> entry : SharedStorages.of(level).claims(storage.get()).entrySet()) {
            if (entry.getValue().purpose() instanceof CraftPurpose.Order claimed && claimed.order().equals(order)) {
                total += entry.getValue().remaining();
            }
        }
        return total;
    }

    /**
     * @return how many of the order's results the golems of the workshop's storage claim, except the golem's own claim. The batches of the workshop
     * are never the golem's own, so they always count.
     */
    public static int claimedByOthers(ServerLevel level, Workshop workshop, UUID order, UUID golem) {
        int total = MachineBatches.claimedForOrder(level, workshop.id(), order);
        Optional<UUID> storage = WorkshopBoards.liveStorage(level, workshop);
        if (storage.isEmpty()) {
            return total;
        }

        for (Map.Entry<UUID, CraftClaim> entry : SharedStorages.of(level).claims(storage.get()).entrySet()) {
            if (!entry.getKey().equals(golem) && entry.getValue().purpose() instanceof CraftPurpose.Order claimed && claimed.order().equals(order)) {
                total += entry.getValue().remaining();
            }
        }
        return total;
    }

    /**
     * @return true if the order has a delivery place among the crafting golems' storage, and none of them has room for the result. A claim is kept
     * reserved while its place is full, because the place is full for every golem. The check depends on the workshop's delivery places, not on whether
     * the claiming golem is loaded: a claim carries no stage, so an unloaded golem's claim is judged the same way as a loaded one's.
     */
    private static boolean deliveryFull(WorkshopLookups lookups, List<GolemEntity> golems, Workshop workshop, Order order) {
        return !golems.isEmpty() && hasDelivery(lookups, golems, workshop, order) && !hasRoom(lookups, golems, workshop, order);
    }

    /**
     * @return how many of the order's results are still free to start: the amount, minus what is delivered, minus what the golems claim. Never
     * negative.
     */
    public static int free(ServerLevel level, Workshop workshop, Order order) {
        // An order with a production is made from its planned silos: single-step runs see nothing free, see Productions.tryStart
        if (Productions.of(level, order.id()).isPresent()) {
            return 0;
        }
        return Math.max(0, order.remaining() - claimed(level, workshop, order.id()));
    }

    /**
     * @return whether the invariant holds for every order of the workshop, see the class doc
     */
    public static boolean balanced(ServerLevel level, Workshop workshop) {
        for (Order order : workshop.orders()) {
            int claimed = claimed(level, workshop, order.id());
            if (order.delivered() < 0 || order.delivered() > order.amount() || order.delivered() + claimed > order.amount()) {
                return false;
            }
        }
        return true;
    }

    /**
     * Records what a container accepted from a golem's run for the order: delivered grows by the count, and never past the amount.
     */
    public static void recordDelivery(ServerLevel level, UUID workshopId, UUID order, int moved) {
        if (moved <= 0) {
            return;
        }

        Optional<Order> open = Workshops.of(level).get(workshopId).flatMap(workshop -> workshop.order(order));
        Workshops.of(level).update(workshopId, workshop -> workshop.order(order)
                .map(found -> workshop.updateOrder(found.withDelivered(moved)))
                .orElse(workshop));
        // An order to the player that became complete: its record is complete, see DeliveryRecords.collected
        if (open.isPresent() && open.get().toPlayer() && open.get().withDelivered(moved).finished()) {
            DeliveryRecords.collected(level, order);
        }
    }

    /**
     * @return the state of the order, see {@link State}. Checked in this order, the first that holds is the state.
     */
    public static State stateOf(ServerLevel level, Workshop workshop, Order order) {
        return stateOf(new WorkshopLookups(level), workshop, order);
    }

    /**
     * The state of the order, as {@link #stateOf(ServerLevel, Workshop, Order)}, with the lookups taken from a shared evaluation. A caller that
     * evaluates many orders at the same instant passes one {@link WorkshopLookups} to all of them, so each golem's sources and storage are resolved
     * once.
     */
    public static State stateOf(WorkshopLookups lookups, Workshop workshop, Order order) {
        State state = evaluate(lookups, workshop, order);
        // A part that is not loaded may be the whole reason for an order to wait or to look stuck, so the order is asleep then. Only the states that
        // say something is happening now are kept: a golem or a machine that is working on it is loaded and truthful. An unloaded golem explains only
        // the states a golem causes, see WorkshopSleep.Sleep#explains.
        if (waitsWhenAsleep(state) && lookups.sleepOf(workshop).explains(state)) {
            return State.ASLEEP;
        }
        // An order to the player is collecting while golems work on it, or are queued to: its items go into its record, see DeliveryRecords
        return order.toPlayer() && (state == State.QUEUED || state == State.IN_PROGRESS) ? State.COLLECTING : state;
    }

    /**
     * @return the state a delivery record's stage shows as, on the board and in the messages
     */
    public static State stateOf(DeliveryRecord.Stage stage) {
        return switch (stage) {
            case COLLECTING -> State.COLLECTING;
            case ON_THE_WAY -> State.ON_THE_WAY;
            case WAITING_PICKUP -> State.WAITING_PICKUP;
        };
    }

    /**
     * @return whether an order in this state, in an asleep workshop, is shown as asleep: every state but the ones that say the order is moving now
     */
    public static boolean waitsWhenAsleep(State state) {
        return switch (state) {
            // A record that waits for pickup needs no golem: the player takes it at a board, or the pickup chest takes it when it is loaded
            case FINISHED, IN_PROGRESS, PROCESSING, ASLEEP, WAITING_PICKUP -> false;
            default -> true;
        };
    }

    /**
     * The state of an order whose production is crafting. A golem at work is crafting. Else what runs in the machines says it, as it does for a
     * single-step order, see {@link #machineState}. Else what the ready steps wait for: a work mat when every mat of the workshop is held, a machine
     * when none is marked or free.
     */
    static State craftingState(ServerLevel level, Production production) {
        if (!production.working().isEmpty()) {
            return State.CRAFTING;
        }
        Optional<Workshop> workshop = Workshops.of(level).get(production.workshop());
        if (workshop.isEmpty()) {
            return State.CRAFTING;
        }
        List<MachineBatch> running = production.running().stream()
                .flatMap(run -> Workshops.of(level).batchAt(GlobalPos.of(level.dimension(), run.machine())).stream())
                .toList();
        if (!running.isEmpty()) {
            // Results that only wait for a golem are not a stuck machine, see ProductionMachines#finished
            List<MachineBatch> busy = running.stream()
                    .filter(batch -> !(isStuck(level, batch) && ProductionMachines.finished(level, production, batch)))
                    .toList();
            return busy.isEmpty() ? State.CRAFTING : machineStateOf(level, busy);
        }

        List<Step> ready = ProductionCrafts.readySteps(production).stream().map(step -> production.plan().steps().get(step)).toList();
        if (ready.stream().anyMatch(step -> !step.machine())) {
            return ProductionCrafts.anyFreeMat(level, workshop.get()) ? State.CRAFTING : State.WAITING_MAT;
        }
        for (Step step : ready) {
            Optional<MachineRecipe> recipe = WorkshopProductions.machineNamed(level, workshop.get(), step.recipe());
            if (recipe.isEmpty()) {
                return State.NO_MACHINE;
            }
            // No golem of its own: a nil id has no reservation to look past
            if (MachineBatches.freeMachines(level, workshop.get(), recipe.get(), Util.NIL_UUID).isEmpty()) {
                return State.WAITING_MACHINE;
            }
        }
        return State.CRAFTING;
    }

    /**
     * The state of an order whose production waits for a place for its target: the blocker a single-step order shows when no place takes the target,
     * else queued, or in progress while a golem delivers it. See {@link #blockedDelivery}.
     */
    private static State deliveringState(WorkshopLookups lookups, Workshop workshop, Production production, Order order) {
        List<GolemEntity> golems = craftingGolems(lookups.level(), workshop);
        if (golems.isEmpty()) {
            return State.NO_GOLEM;
        }

        Optional<State> blocked = blockedDelivery(lookups, golems, workshop, order);
        if (blocked.isPresent()) {
            return blocked.get();
        }
        return production.working().isEmpty() ? State.QUEUED : State.IN_PROGRESS;
    }

    /**
     * @return the state that says why no place takes the order's items, as a single-step order shows it: an order to the player has no loaded record
     * place, else the target's chunk is unloaded, no container takes the item, or the container has no room. Empty when a place takes them.
     */
    private static Optional<State> blockedDelivery(WorkshopLookups lookups, List<GolemEntity> golems, Workshop workshop, Order order) {
        ServerLevel level = lookups.level();
        Optional<BlockPos> wanted = order.target().or(() -> workshop.settings().delivery());
        if (order.toPlayer()) {
            // The record takes the items at a loaded delivery place, which needs no room: that place is all the order waits for
            boolean placed = golems.stream().anyMatch(golem -> lookups.storageOf(golem)
                    .flatMap(storage -> CraftPlanning.recordPlace(storage, golem, order, workshop.settings().delivery())).isPresent());
            return placed ? Optional.empty() : Optional.of(State.NO_ACCEPTOR);
        }
        if (isUnloaded(level, golems, wanted)) {
            return Optional.of(State.UNREACHABLE);
        }
        if (!hasDelivery(lookups, golems, workshop, order)) {
            return Optional.of(wanted.isPresent() ? State.NO_TARGET : State.NO_ACCEPTOR);
        }
        if (!hasRoom(lookups, golems, workshop, order)) {
            return Optional.of(State.NO_ROOM);
        }
        return Optional.empty();
    }

    private static State evaluate(WorkshopLookups lookups, Workshop workshop, Order order) {
        ServerLevel level = lookups.level();
        if (order.finished()) {
            return State.FINISHED;
        }

        // A production collects the order's raw materials from its storage, see Productions: it is collecting, or waiting when the storage lacks them
        Optional<Production> production = Productions.of(level, order.id());
        if (production.isPresent()) {
            Optional<State> cut = ProductionStall.unreachable(level, workshop, production.get());
            if (cut.isPresent()) {
                return cut.get();
            }
            if (production.get().stage() == Production.Stage.RETURNING) {
                return State.RETURNING;
            }
            if (production.get().stage() == Production.Stage.CRAFTING) {
                return craftingState(level, production.get());
            }
            if (production.get().stage() == Production.Stage.DELIVERING) {
                return deliveringState(lookups, workshop, production.get(), order);
            }
            return Productions.missingOf(level, production.get()).isEmpty() ? State.COLLECTING : State.WAITING_INGREDIENTS;
        }

        if (claimed(level, workshop, order.id()) > 0) {
            // Claimed results wait on a full delivery place: the order says so, not that a run is in progress
            if (!order.toPlayer() && deliveryFull(lookups, craftingGolems(level, workshop), workshop, order)) {
                return State.NO_ROOM;
            }
            return machineState(level, workshop, order.id()).orElse(State.IN_PROGRESS);
        }

        List<GolemEntity> golems = craftingGolems(level, workshop);
        if (golems.isEmpty()) {
            return State.NO_GOLEM;
        }

        if (golems.stream().noneMatch(golem -> golem.getWorkplace(level).map(place -> !place.links().isEmpty()).orElse(false))) {
            return State.NO_STORAGE;
        }

        if (golems.stream().noneMatch(golem -> makes(lookups.sourcesOf(golem), order))) {
            return State.NO_RECIPE;
        }

        Optional<State> blocked = blockedDelivery(lookups, golems, workshop, order);
        if (blocked.isPresent()) {
            return blocked.get();
        }

        if (!missing(lookups, workshop, order).isEmpty()) {
            // The golems could make it in steps: why they have not started says more than the ingredients
            Optional<State> refused = Productions.refusalOf(level, workshop, order);
            if (refused.isPresent()) {
                return refused.get();
            }
            // What the order lacks may only be missing for want of a machine that would make it
            return Productions.needsAMachine(level, workshop, order) ? State.NO_MACHINE : State.WAITING_INGREDIENTS;
        }

        Optional<State> machine = machineWait(lookups, golems, workshop, order);
        if (machine.isPresent()) {
            return machine.get();
        }
        return State.QUEUED;
    }

    /**
     * The state of the machine batches of the order that still owe results. The precedence is: a stuck batch first, then a batch that waits for fuel,
     * then a batch that runs. A batch that runs is not an error, so PROCESSING is shown as it is. A batch that waits for fuel is not stuck, see
     * {@link #isStuck}.
     *
     * @return the state, or empty if no batch of the order owes results
     */
    private static Optional<State> machineState(ServerLevel level, Workshop workshop, UUID order) {
        List<MachineBatch> owing = MachineBatches.batchesForOrder(level, workshop.id(), order).stream().filter(batch -> batch.claim() > 0).toList();
        return owing.isEmpty() ? Optional.empty() : Optional.of(machineStateOf(level, owing));
    }

    private static State machineStateOf(ServerLevel level, List<MachineBatch> owing) {
        if (owing.stream().anyMatch(batch -> isStuck(level, batch))) {
            return State.MACHINE_STUCK;
        }

        if (owing.stream().anyMatch(batch -> waitsForFuel(level, batch))) {
            return State.WAITING_FUEL;
        }
        return State.PROCESSING;
    }

    /**
     * @return true if the batch's machine is loaded, is not lit, its fuel slot is empty, and it has a way to get fuel, see {@link #hasFuelSource}: the
     * machine has nothing to burn, and fuel arriving is all it waits for. An unloaded machine is not judged, and neither is a batch of another dimension.
     */
    public static boolean waitsForFuel(ServerLevel level, MachineBatch batch) {
        if (!batch.machine().dimension().equals(level.dimension())) {
            return false;
        }

        BlockPos pos = batch.machine().pos();
        if (!level.isLoaded(pos)) {
            return false;
        }

        BlockState block = level.getBlockState(pos);
        boolean lit = block.hasProperty(BlockStateProperties.LIT) && block.getValue(BlockStateProperties.LIT);
        return !lit && level.getBlockEntity(pos) instanceof AbstractFurnaceBlockEntity furnace && furnace.getItem(1).isEmpty()
                && !holdsResultsOnly(furnace) && hasFuelSource(level, batch);
    }

    /**
     * @return true if the furnace has made what it was given and holds only the results: its input is empty and its result is not. Its last fuel
     * burnt with the results, so it owes no fuel, and the batch does not wait for fuel while the results wait to be collected.
     */
    private static boolean holdsResultsOnly(AbstractFurnaceBlockEntity furnace) {
        return furnace.getItem(0).isEmpty() && !furnace.getItem(2).isEmpty();
    }

    /**
     * @return true if the batch's machine has a fuel target, or a side that takes fuel, in its workshop: fuel can reach it. A machine with neither
     * cannot get fuel, so an empty one is stuck rather than waiting for fuel.
     */
    public static boolean hasFuelSource(ServerLevel level, MachineBatch batch) {
        return Workshops.of(level).get(batch.workshop())
                .flatMap(workshop -> workshop.partAt(batch.machine().pos()).flatMap(WorkshopPart::machine))
                .map(machine -> machine.fuel().isPresent() || machine.sides().containsValue(MachineSide.FUEL))
                .orElse(false);
    }

    /**
     * @return true if the batch is stuck: its state says so, and it is not one that waits for fuel. A batch without fuel in a machine that can take
     * fuel is shown as waiting, and recovers when the fuel arrives.
     */
    public static boolean isStuck(ServerLevel level, MachineBatch batch) {
        return batch.state() == MachineBatch.State.STUCK && !waitsForFuel(level, batch);
    }

    /**
     * An order that only a machine makes waits for one: NO_MACHINE if no machine of the kind is marked, WAITING_MACHINE if one is marked but none is free
     * now. Empty if a golem's tablet makes the order, or a free machine can start it.
     */
    private static Optional<State> machineWait(WorkshopLookups lookups, List<GolemEntity> golems, Workshop workshop, Order order) {
        ServerLevel level = lookups.level();
        List<MachineRecipe> makers = machinesMaking(lookups, golems, order.result());
        if (makers.isEmpty()) {
            return Optional.empty();
        }

        for (GolemEntity golem : golems) {
            for (MachineRecipe maker : makers) {
                if (MachineBatches.freeMachine(level, workshop, maker, golem.getUUID()).isPresent()) {
                    return Optional.empty();
                }
            }
        }

        boolean marked = makers.stream().anyMatch(maker -> MachineBatches.markedFor(level, workshop, maker).isPresent());
        return Optional.of(marked ? State.WAITING_MACHINE : State.NO_MACHINE);
    }

    /**
     * @return the machine recipes that make the item, from the golems' sources, if the item is made only in machines. Empty if a tablet of a golem
     * makes it, or no source does.
     */
    public static List<MachineRecipe> machinesMaking(WorkshopLookups lookups, List<GolemEntity> golems, ItemStack result) {
        List<MachineRecipe> makers = new ArrayList<>();
        for (GolemEntity golem : golems) {
            for (WorkshopRecipes.Source source : lookups.sourcesOf(golem)) {
                if (!ItemStack.isSameItemSameComponents(source.recipe().result(), result)) {
                    continue;
                }

                if (!(source.recipe() instanceof MachineRecipe machine)) {
                    return List.of();
                }
                makers.add(machine);
            }
        }
        return makers;
    }

    /**
     * @return the ingredients the order's next crafts need that the golems cannot supply, with how many are missing. Empty if nothing is missing, or if
     * no crafting golem makes the item. The crafts are the ones a golem would start now, see {@link WorkshopOrders#ingredients}.
     */
    public static List<CraftPlanning.Ingredient> missing(ServerLevel level, Workshop workshop, Order order) {
        return missing(new WorkshopLookups(level), workshop, order);
    }

    /**
     * {@link #missing(ServerLevel, Workshop, Order)} with the lookups taken from a shared evaluation.
     */
    public static List<CraftPlanning.Ingredient> missing(WorkshopLookups lookups, Workshop workshop, Order order) {
        return WorkshopOrders.ingredientsForNext(lookups, workshop, order).stream()
                .filter(ingredient -> ingredient.missing() > 0)
                .toList();
    }

    /**
     * @return the loaded golems of the workshop's storage that craft: the others cannot start an order
     */
    public static List<GolemEntity> craftingGolems(ServerLevel level, Workshop workshop) {
        return loadedGolems(level, workshop).stream()
                .filter(golem -> golem.getJob().filter(job -> job instanceof CraftingJob).isPresent())
                .toList();
    }

    /**
     * @return true if the wanted container is linked to a golem's workplace but its chunk is not loaded: it may be there, so it is unreachable rather
     * than missing
     */
    private static boolean isUnloaded(ServerLevel level, List<GolemEntity> golems, Optional<BlockPos> wanted) {
        if (wanted.isEmpty()) {
            return false;
        }

        return golems.stream()
                .flatMap(golem -> golem.getWorkplace(level).stream())
                .flatMap(place -> place.links().stream())
                .anyMatch(link -> link.pos().equals(wanted.get()) && !level.isLoaded(link.pos()));
    }

    /**
     * @return true if some golem's delivery container for the order has room for the result
     */
    private static boolean hasRoom(WorkshopLookups lookups, List<GolemEntity> golems, Workshop workshop, Order order) {
        for (GolemEntity golem : golems) {
            Optional<StorageIndex> storage = lookups.storageOf(golem);
            if (storage.isEmpty()) {
                continue;
            }

            Optional<StorageContainer> target = CraftPlanning.deliveryFor(storage.get(), golem, order, workshop.settings().delivery(), order.result());
            if (target.isPresent() && CraftPlanning.hasRoom(target.get(), order.result())) {
                return true;
            }
        }
        return false;
    }

    private static boolean makes(List<WorkshopRecipes.Source> sources, Order order) {
        return sources.stream()
                .anyMatch(source -> ItemStack.isSameItemSameComponents(source.recipe().result(), order.result()));
    }

    private static boolean hasDelivery(WorkshopLookups lookups, List<GolemEntity> golems, Workshop workshop, Order order) {
        for (GolemEntity golem : golems) {
            Optional<StorageIndex> storage = lookups.storageOf(golem);
            if (storage.isEmpty()) {
                continue;
            }

            if (CraftPlanning.deliveryFor(storage.get(), golem, order, workshop.settings().delivery(), order.result()).isPresent()) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return the golems of the workshop's storage that are loaded, in member order
     */
    public static List<GolemEntity> loadedGolems(ServerLevel level, Workshop workshop) {
        Optional<UUID> storage = WorkshopBoards.liveStorage(level, workshop);
        if (storage.isEmpty()) {
            return List.of();
        }

        List<GolemEntity> golems = new ArrayList<>();
        for (UUID member : SharedStorages.of(level).members(storage.get())) {
            if (level.getEntity(member) instanceof GolemEntity golem) {
                golems.add(golem);
            }
        }
        return golems;
    }
}
