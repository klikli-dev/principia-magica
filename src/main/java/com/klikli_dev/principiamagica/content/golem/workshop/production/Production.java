// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * A production: the saved plan of an order that the golems cannot make in one step. It starts in {@link Stage#CRAFTING}. Its raw items stay in the
 * storage of its workshop until a golem fetches them for a step; the raw items not fetched yet are reserved in the storage, see {@link Productions}.
 * {@link #fetched} is the per-kind ledger of raw items already fetched, so reserved = plan raw - fetched.
 * <p>
 * While it crafts, the golems make the steps: intermediates come from the slates the production owns, raws straight from the linked supply containers,
 * and {@link #finished} says which crafts of each step are done, {@link #working} which crafts a golem has taken and where it is with them, see
 * {@link Work}, and {@link #running} which crafts are in machines, see {@link MachineRun}. The slates hold only intermediates, surplus and targets
 * that cannot be delivered yet.
 * <p>
 * At most one production exists per order. A production is saved with the workshop's data, and a saved production that does not keep its rules is
 * dropped alone when the save loads.
 *
 * @param order    the order the production makes the items of
 * @param workshop the workshop of the order
 * @param storage  the shared storage of the workshop, which holds the raw items
 * @param plan     the complete plan, see {@link ProductionPlan}
 * @param stage    where the production is, see {@link Stage}
 * @param slates the archive slate positions the production owns, across one or more walls
 * @param fetched  how many of each raw item of the plan the production has already fetched, never above the plan's raw count. The rest is reserved in
 *                 storage; when a raw is fetched into a golem's pouch the ledger grows in the same step
 * @param finished the crafts of each step that are finished: their results are in the slates, or delivered, see {@link Span}
 * @param working  the golems' work on the crafts, one entry for each golem that has taken crafts, see {@link Work}
 * @param running  the crafts of the machine steps that are in machines, one entry for each machine, see {@link MachineRun}
 */
public record Production(UUID order, UUID workshop, UUID storage, ProductionPlan plan, Stage stage, List<BlockPos> slates, List<Amount> fetched,
                         List<Span> finished, List<Work> working, List<MachineRun> running) {

    /**
     * The most slates one production owns. One order may use many blocks across several walls (a 5x4 wall has 19 slates, and a
     * workshop may link many walls), so this bounds the saved form generously while staying finite.
     */
    public static final int MAX_SLATES = 4096;

    /**
     * The most golems that work on one production at once. Bounds the saved form.
     */
    public static final int MAX_WORKERS = 64;

    /**
     * Where a production is. The names are saved.
     */
    public enum Stage implements StringRepresentable {
        /** The golems craft the steps, fetching raws from storage and intermediates from the order's slates. */
        CRAFTING,
        /** The production ends, and its slates still hold items the golems give back to the storage. */
        RETURNING,
        /**
         * The crafts are done, and the target waits in the slates of the production until its order has a place for it: the golems
         * deliver it from there, see ProductionCrafts.claimDelivery.
         */
        DELIVERING;

        public static final Codec<Stage> CODEC = StringRepresentable.fromEnum(Stage::values);

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Codec<Production> CODEC = RecordCodecBuilder.<Production>create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("order").forGetter(Production::order),
            UUIDUtil.CODEC.fieldOf("workshop").forGetter(Production::workshop),
            UUIDUtil.CODEC.fieldOf("storage").forGetter(Production::storage),
            ProductionPlan.CODEC.fieldOf("plan").forGetter(Production::plan),
            Stage.CODEC.fieldOf("stage").forGetter(Production::stage),
            ProductionCodecs.bounded(BlockPos.CODEC, MAX_SLATES).fieldOf("slates").forGetter(Production::slates),
            ProductionCodecs.bounded(Amount.CODEC, ProductionLimits.MAX_KINDS).fieldOf("fetched").forGetter(Production::fetched),
            ProductionCodecs.bounded(Span.CODEC, ProductionLimits.MAX_STEPS * 2).optionalFieldOf("finished", List.of()).forGetter(Production::finished),
            ProductionCodecs.bounded(Work.CODEC, MAX_WORKERS).optionalFieldOf("working", List.of()).forGetter(Production::working),
            ProductionCodecs.bounded(MachineRun.CODEC, MAX_WORKERS).optionalFieldOf("running", List.of()).forGetter(Production::running)
    ).apply(instance, Production::new)).comapFlatMap(
            production -> {
                Optional<String> problem = production.problem();
                return problem.isPresent() ? DataResult.error(problem::get) : DataResult.success(production);
            },
            production -> production);

    public Production {
        stage = stage == null ? Stage.CRAFTING : stage;
        slates = List.copyOf(slates == null ? List.of() : slates);
        fetched = List.copyOf(fetched == null ? List.of() : fetched);
        finished = List.copyOf(finished == null ? List.of() : finished);
        working = List.copyOf(working == null ? List.of() : working);
        running = List.copyOf(running == null ? List.of() : running);
    }

    /**
     * @return what is wrong with the production, or empty if it keeps its rules: a complete plan of at least one item, slates named once, fetched
     * items that the plan takes, and crafts that are in the steps' ranges, not finished, worked or in a machine twice; working only while crafting or
     * delivering
     */
    public Optional<String> problem() {
        if (this.plan == null || this.plan.outcome() != ProductionPlan.Outcome.COMPLETE || this.plan.amount() < 1) {
            return Optional.of("a production has a complete plan of at least one item");
        }
        if (this.plan.problem().isPresent()) {
            return Optional.of("a production has a plan that does not hold: " + this.plan.problem().get());
        }
        for (int index = 0; index < this.plan.raw().size(); index++) {
            for (int other = index + 1; other < this.plan.raw().size(); other++) {
                if (ItemStack.isSameItemSameComponents(this.plan.raw().get(index).item(), this.plan.raw().get(other).item())) {
                    return Optional.of("a production's plan takes an item in two entries");
                }
            }
        }
        Set<BlockPos> distinct = new HashSet<>(this.slates);
        if (distinct.size() != this.slates.size()) {
            return Optional.of("a production names a slate twice");
        }
        for (Amount made : this.fetched) {
            if (made.count() < 1) {
                return Optional.of("a production fetched no items of a kind");
            }
            if (this.fetchedOf(made.item()) > this.rawOf(made.item())) {
                return Optional.of("a production fetched more raws than its plan takes");
            }
        }
        return this.progressProblem();
    }

    /**
     * @return what is wrong with the crafts: the finished spans and the work of each golem, see {@link #problem()}
     */
    private Optional<String> progressProblem() {
        if (!this.finished.isEmpty() || !this.working.isEmpty() || !this.running.isEmpty()) {
            if (this.plan.steps().isEmpty()) {
                return Optional.of("a production has crafts but no steps");
            }
        }
        for (Span span : this.finished) {
            if (span.step() >= this.plan.steps().size() || span.end() > this.craftsOf(span.step())) {
                return Optional.of("a production finished a craft its step does not have");
            }
        }
        for (int index = 0; index < this.finished.size(); index++) {
            for (int other = index + 1; other < this.finished.size(); other++) {
                if (overlaps(this.finished.get(index), this.finished.get(other))) {
                    return Optional.of("a production finished a craft twice");
                }
            }
        }
        if (!this.working.isEmpty() && this.stage != Stage.CRAFTING && this.stage != Stage.DELIVERING) {
            return Optional.of("a production works only while it crafts or delivers");
        }
        if (!this.running.isEmpty() && this.stage != Stage.CRAFTING) {
            return Optional.of("a production has crafts in machines only while it crafts");
        }
        Set<UUID> golems = new HashSet<>();
        Set<BlockPos> mats = new HashSet<>();
        List<Span> ranges = new ArrayList<>();
        for (Work work : this.working) {
            Optional<String> problem = work.problem();
            if (problem.isPresent()) {
                return problem;
            }
            if (work.step() >= this.plan.steps().size() || work.end() > this.craftsOf(work.step())) {
                return Optional.of("a work takes a craft its step does not have");
            }
            // A work with no craft left holds no mat or machine any more: it only carries results or raws
            if (!golems.add(work.golem()) || (work.crafts() > 0 && !mats.add(work.mat()))) {
                return Optional.of("a work is held by one golem and one mat only");
            }
            for (Amount raw : work.raws()) {
                if (this.rawOf(raw.item()) <= 0) {
                    return Optional.of("a work holds a raw item the plan does not take");
                }
                int held = 0;
                for (Work other : this.working) {
                    for (Amount amount : other.raws()) {
                        if (ItemStack.isSameItemSameComponents(amount.item(), raw.item())) {
                            held += amount.count();
                        }
                    }
                }
                if (held > this.fetchedOf(raw.item())) {
                    return Optional.of("a work holds more raws than the production fetched");
                }
            }
            if (work.made() + work.crafts() > 0) {
                ranges.add(new Span(work.step(), work.start(), work.made() + work.crafts()));
            }
        }
        for (MachineRun run : this.running) {
            if (run.step() >= this.plan.steps().size() || !this.plan.steps().get(run.step()).machine() || run.end() > this.craftsOf(run.step())) {
                return Optional.of("a machine runs a craft its step does not have");
            }
            if (!mats.add(run.machine())) {
                return Optional.of("a production has two runs in one machine");
            }
            ranges.add(new Span(run.step(), run.start(), run.crafts()));
        }
        for (int index = 0; index < ranges.size(); index++) {
            for (int other = index + 1; other < ranges.size(); other++) {
                if (overlaps(ranges.get(index), ranges.get(other))) {
                    return Optional.of("two works take the same craft");
                }
            }
            for (Span span : this.finished) {
                if (overlaps(ranges.get(index), span)) {
                    return Optional.of("a work takes a craft that is finished");
                }
            }
        }
        return Optional.empty();
    }

    /**
     * @return whether two spans of the same step share a craft
     */
    static boolean overlaps(Span a, Span b) {
        return a.step() == b.step() && a.start() < b.end() && b.start() < a.end();
    }

    /**
     * @return the number of the step's crafts in the plan, or zero for a step that does not exist
     */
    public int craftsOf(int step) {
        return step >= 0 && step < this.plan.steps().size() ? this.plan.steps().get(step).crafts() : 0;
    }

    /**
     * @return how many crafts of the step are finished
     */
    public int finishedOf(int step) {
        int total = 0;
        for (Span span : this.finished) {
            if (span.step() == step) {
                total += span.count();
            }
        }
        return total;
    }

    /**
     * @return how many crafts of all steps are finished
     */
    public int finishedTotal() {
        int total = 0;
        for (Span span : this.finished) {
            total += span.count();
        }
        return total;
    }

    /**
     * @return whether every craft of every step is finished
     */
    public boolean allFinished() {
        for (int step = 0; step < this.plan.steps().size(); step++) {
            if (this.finishedOf(step) < this.craftsOf(step)) {
                return false;
            }
        }
        return true;
    }

    /**
     * @return the work of the golem, if it has one
     */
    public Optional<Work> workOf(UUID golem) {
        return this.working.stream().filter(work -> work.golem().equals(golem)).findFirst();
    }

    /**
     * @return the work held at the mat, if a golem holds it
     */
    public Optional<Work> workAt(BlockPos mat) {
        return this.working.stream().filter(work -> work.mat().equals(mat)).findFirst();
    }

    /**
     * @return how many of the kind the golems' work holds in their pouches: the outputs of the made crafts, see {@link Work#outputs}
     */
    public int outputsOf(ItemStack kind) {
        int total = 0;
        for (Work work : this.working) {
            for (Amount output : work.outputs()) {
                if (ItemStack.isSameItemSameComponents(output.item(), kind)) {
                    total += output.count();
                }
            }
        }
        return total;
    }

    /**
     * @return how many of the kind the plan takes from the storage in all
     */
    public int rawOf(ItemStack kind) {
        int total = 0;
        for (Amount raw : this.plan.raw()) {
            if (ItemStack.isSameItemSameComponents(raw.item(), kind)) {
                total += raw.count();
            }
        }
        return total;
    }

    /**
     * @return how many of the kind the production has fetched into golems' pouches or used in crafts so far
     */
    public int fetchedOf(ItemStack kind) {
        int total = 0;
        for (Amount made : this.fetched) {
            if (ItemStack.isSameItemSameComponents(made.item(), kind)) {
                total += made.count();
            }
        }
        return total;
    }

    /**
     * @return how many of the kind the plan still reserves in storage: plan raw minus fetched, never below zero
     */
    public int reservedOf(ItemStack kind) {
        return Math.max(0, this.rawOf(kind) - this.fetchedOf(kind));
    }

    /**
     * @return how many raw items the production has fetched, all kinds together
     */
    public int fetchedCount() {
        int total = 0;
        for (Amount made : this.fetched) {
            total += made.count();
        }
        return total;
    }

    /**
     * @return how many raw items the production has not fetched yet, all kinds together
     */
    public int outstandingCount() {
        int total = 0;
        for (Amount raw : this.plan.raw()) {
            total += this.reservedOf(raw.item());
        }
        return total;
    }

    /**
     * @return the production with the fetched ledger replaced
     */
    public Production withFetched(List<Amount> newFetched) {
        return new Production(this.order, this.workshop, this.storage, this.plan, this.stage, this.slates, newFetched, this.finished,
                this.working, this.running);
    }

    /**
     * @return the production in another stage; the fetched ledger is kept as the history of raws that entered the production
     */
    public Production withStage(Stage newStage) {
        return new Production(this.order, this.workshop, this.storage, this.plan, newStage, this.slates, this.fetched, this.finished,
                this.working, this.running);
    }

    /**
     * @return the production with its slates replaced
     */
    public Production withSlates(List<BlockPos> newSlates) {
        return new Production(this.order, this.workshop, this.storage, this.plan, this.stage, newSlates, this.fetched, this.finished,
                this.working, this.running);
    }

    /**
     * @return the production with the finished spans replaced
     */
    public Production withFinished(List<Span> newFinished) {
        return new Production(this.order, this.workshop, this.storage, this.plan, this.stage, this.slates, this.fetched, newFinished,
                this.working, this.running);
    }

    /**
     * @return the run of the machine at the position, if the production has crafts in it
     */
    public Optional<MachineRun> runAt(BlockPos machine) {
        return this.running.stream().filter(run -> run.machine().equals(machine)).findFirst();
    }

    /**
     * The production with its work ended: the work's made crafts count as finished, since their inputs are gone for good, and no work is held. The
     * results still in a golem's pouch are left to the golem, see {@link Work#outputs}. What is in machines is left to the machines' batches.
     */
    public Production withWorkEnded() {
        List<Span> done = new ArrayList<>(this.finished);
        for (Work work : this.working) {
            if (work.made() > 0) {
                done.add(new Span(work.step(), work.start(), work.made()));
            }
        }
        return this.withFinished(done).withWorking(List.of()).withRunning(List.of());
    }

    public Production withWorking(List<Work> newWorking) {
        return new Production(this.order, this.workshop, this.storage, this.plan, this.stage, this.slates, this.fetched, this.finished,
                newWorking, this.running);
    }

    /**
     * @return the production with the crafts in machines replaced
     */
    public Production withRunning(List<MachineRun> newRunning) {
        return new Production(this.order, this.workshop, this.storage, this.plan, this.stage, this.slates, this.fetched, this.finished,
                this.working, newRunning);
    }
}
