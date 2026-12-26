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
 * A production: the saved plan of an order that the golems cannot make in one step. Its raw items are taken from the storage of its workshop into the
 * silos of the workshop, which are owned by the order until the production ends. The items the production still has to collect are the raw items of
 * its plan minus {@link #collected}; while it collects, those are reserved in the storage, see {@link Productions}.
 * <p>
 * While it crafts, the golems make the steps from the silos: {@link #finished} says which crafts of each step are done, and {@link #working} says
 * which crafts a golem has taken and where it is with them, see {@link Work}, and {@link #running} which crafts are in machines, see
 * {@link MachineRun}. The collected count is then the raw items the silos hold.
 * <p>
 * At most one production exists per order. A production is saved with the workshop's data, and a saved production that does not keep its rules is
 * dropped alone when the save loads.
 *
 * @param order     the order the production makes the items of
 * @param workshop  the workshop of the order
 * @param storage   the shared storage of the workshop, which holds the raw items
 * @param plan      the complete plan, see {@link ProductionPlan}
 * @param stage     where the production is, see {@link Stage}
 * @param silos     the silos the production owns, at their lower positions
 * @param collected how many of each raw item of the plan the production has collected into its silos, never above the plan's raw count. Only while it
 *                  collects: from crafting on, the silos hold the truth and this is empty, see {@link #withStage}
 * @param carried   what each golem carries for the production, by golem: the items are out of the storage and not yet in a silo. Collected and carried
 *                  together never pass the plan's raw count of an item, see {@link #problem()}
 * @param finished  the crafts of each step that are finished: their results are in the silos, or delivered, see {@link Span}
 * @param working   the golems' work on the crafts, one entry for each golem that has taken crafts, see {@link Work}
 * @param running   the crafts of the machine steps that are in machines, one entry for each machine, see {@link MachineRun}
 */
public record Production(UUID order, UUID workshop, UUID storage, ProductionPlan plan, Stage stage, List<BlockPos> silos, List<Amount> collected,
                         List<Carry> carried, List<Span> finished, List<Work> working, List<MachineRun> running) {

    /**
     * The most silos one production owns. Bounds the saved form.
     */
    public static final int MAX_SILOS = 64;

    /**
     * The most golems that carry items for one production at once. Bounds the saved form.
     */
    public static final int MAX_CARRIES = 64;

    /**
     * The most golems that work on one production at once. Bounds the saved form.
     */
    public static final int MAX_WORKERS = 64;

    /**
     * Where a production is. Appended only: the names are saved.
     */
    public enum Stage implements StringRepresentable {
        /** The golems collect the raw items from the storage into the silos. The items are reserved in the storage while the stage lasts. */
        COLLECTING,
        /** The golems craft the steps from the silos, see the crafting slice. */
        CRAFTING,
        /** The production ends, and its silos still hold items the golems give back to the storage. */
        RETURNING,
        /**
         * The crafts are done, and the target waits in a silo of the production until its order has a place for it: the golems deliver it from there,
         * see ProductionCrafts.claimDelivery. Appended.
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
            ProductionCodecs.bounded(BlockPos.CODEC, MAX_SILOS).fieldOf("silos").forGetter(Production::silos),
            ProductionCodecs.bounded(Amount.CODEC, ProductionLimits.MAX_KINDS).fieldOf("collected").forGetter(Production::collected),
            ProductionCodecs.bounded(Carry.CODEC, MAX_CARRIES).optionalFieldOf("carried", List.of()).forGetter(Production::carried),
            ProductionCodecs.bounded(Span.CODEC, ProductionLimits.MAX_STEPS * 2).optionalFieldOf("finished", List.of()).forGetter(Production::finished),
            ProductionCodecs.bounded(Work.CODEC, MAX_WORKERS).optionalFieldOf("working", List.of()).forGetter(Production::working),
            ProductionCodecs.bounded(MachineRun.CODEC, MAX_WORKERS).optionalFieldOf("running", List.of()).forGetter(Production::running)
    ).apply(instance, Production::new)).comapFlatMap(
            production -> {
                Optional<String> problem = production.problem();
                return problem.isPresent() ? DataResult.error(problem::get) : DataResult.success(production);
            },
            production -> production);

    /**
     * A production saved before the carried items: none is carried.
     */
    public Production(UUID order, UUID workshop, UUID storage, ProductionPlan plan, Stage stage, List<BlockPos> silos, List<Amount> collected) {
        this(order, workshop, storage, plan, stage, silos, collected, List.of(), List.of(), List.of(), List.of());
    }

    /**
     * A production saved before the crafts: none is finished, and no golem works.
     */
    public Production(UUID order, UUID workshop, UUID storage, ProductionPlan plan, Stage stage, List<BlockPos> silos, List<Amount> collected,
                      List<Carry> carried) {
        this(order, workshop, storage, plan, stage, silos, collected, carried, List.of(), List.of(), List.of());
    }

    /**
     * A production saved before the machine steps: nothing is in a machine.
     */
    public Production(UUID order, UUID workshop, UUID storage, ProductionPlan plan, Stage stage, List<BlockPos> silos, List<Amount> collected,
                      List<Carry> carried, List<Span> finished, List<Work> working) {
        this(order, workshop, storage, plan, stage, silos, collected, carried, finished, working, List.of());
    }

    public Production {
        stage = stage == null ? Stage.COLLECTING : stage;
        silos = List.copyOf(silos == null ? List.of() : silos);
        collected = List.copyOf(collected == null ? List.of() : collected);
        carried = List.copyOf(carried == null ? List.of() : carried);
        finished = List.copyOf(finished == null ? List.of() : finished);
        working = List.copyOf(working == null ? List.of() : working);
        running = List.copyOf(running == null ? List.of() : running);
    }

    /**
     * @return what is wrong with the production, or empty if it keeps its rules: a complete plan of at least one item, silos named once, collected
     * items that the plan takes, carries that fit, and crafts that are in the steps' ranges, not finished, worked or in a machine twice; working only
     * while crafting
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
        Set<BlockPos> distinct = new HashSet<>(this.silos);
        if (distinct.size() != this.silos.size()) {
            return Optional.of("a production names a silo twice");
        }
        if (!this.collected.isEmpty() && this.stage != Stage.COLLECTING) {
            return Optional.of("a production collects items only while it collects");
        }
        for (Amount made : this.collected) {
            if (made.count() < 1) {
                return Optional.of("a production collected no items of a kind");
            }
            if (this.collectedOf(made.item()) > this.rawOf(made.item())) {
                return Optional.of("a production collected more than its plan takes");
            }
        }
        Set<UUID> golems = new HashSet<>();
        for (Carry carry : this.carried) {
            if (carry.count() < 1) {
                return Optional.of("a production carries no items of a kind");
            }
            if (!golems.add(carry.golem())) {
                return Optional.of("a production carries for one golem twice");
            }
            if (this.collectedOf(carry.item()) + this.carriedOf(carry.item()) > this.rawOf(carry.item())) {
                return Optional.of("a production carries and collects more than its plan takes");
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
            // A work with no craft left holds no mat or machine any more: it only carries results
            if (!golems.add(work.golem()) || (work.crafts() > 0 && !mats.add(work.mat()))) {
                return Optional.of("a work is held by one golem and one mat only");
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
     * @return how many of the kind the golems carry for the production, over all golems
     */
    public int carriedOf(ItemStack kind) {
        int total = 0;
        for (Carry carry : this.carried) {
            if (ItemStack.isSameItemSameComponents(carry.item(), kind)) {
                total += carry.count();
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
     * @return how many of the kind the production has collected so far
     */
    public int collectedOf(ItemStack kind) {
        int total = 0;
        for (Amount made : this.collected) {
            if (ItemStack.isSameItemSameComponents(made.item(), kind)) {
                total += made.count();
            }
        }
        return total;
    }

    /**
     * @return how many raw items the production still has to collect, all kinds together
     */
    public int outstandingCount() {
        int total = 0;
        for (Amount raw : this.plan.raw()) {
            total += Math.max(0, raw.count() - this.collectedOf(raw.item()));
        }
        return total;
    }

    /**
     * @return the production with the collected items replaced
     */
    public Production withCollected(List<Amount> newCollected) {
        return new Production(this.order, this.workshop, this.storage, this.plan, this.stage, this.silos, newCollected, this.carried, this.finished,
                this.working, this.running);
    }

    /**
     * @return the production in another stage. The collected count only counts while the production collects: once it leaves the collecting stage, the
     * silos' real contents are the truth, and the collected items are dropped
     */
    public Production withStage(Stage newStage) {
        List<Amount> kept = newStage == Stage.COLLECTING ? this.collected : List.of();
        return new Production(this.order, this.workshop, this.storage, this.plan, newStage, this.silos, kept, this.carried, this.finished,
                this.working, this.running);
    }

    /**
     * @return the production with its silos replaced
     */
    public Production withSilos(List<BlockPos> newSilos) {
        return new Production(this.order, this.workshop, this.storage, this.plan, this.stage, newSilos, this.collected, this.carried, this.finished,
                this.working, this.running);
    }

    /**
     * @return the production with what the golems carry replaced
     */
    public Production withCarried(List<Carry> newCarried) {
        return new Production(this.order, this.workshop, this.storage, this.plan, this.stage, this.silos, this.collected, newCarried, this.finished,
                this.working, this.running);
    }

    /**
     * @return the production with the finished spans replaced
     */
    public Production withFinished(List<Span> newFinished) {
        return new Production(this.order, this.workshop, this.storage, this.plan, this.stage, this.silos, this.collected, this.carried, newFinished,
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
        return new Production(this.order, this.workshop, this.storage, this.plan, this.stage, this.silos, this.collected, this.carried, this.finished,
                newWorking, this.running);
    }

    /**
     * @return the production with the crafts in machines replaced
     */
    public Production withRunning(List<MachineRun> newRunning) {
        return new Production(this.order, this.workshop, this.storage, this.plan, this.stage, this.silos, this.collected, this.carried, this.finished,
                this.working, newRunning);
    }
}
