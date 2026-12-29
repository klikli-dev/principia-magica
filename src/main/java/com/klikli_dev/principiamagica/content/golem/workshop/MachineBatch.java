// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;

import java.util.Optional;
import java.util.UUID;

/**
 * A batch running in a machine: the crafts a golem put into the machine, for a purpose, and what the machine has given out since. A batch is saved
 * with the workshop, not with the golem, so any crafting golem of the workshop can collect it, also after a restart, the golem's death or its pickup.
 * <p>
 * The batch carries the claim on the results it still owes, see {@link #claim}: from the step the golem hands its inputs over to the machine, the
 * claim is the batch's and no longer the golem's, so the accounting counts it exactly once. There is at most one batch per machine position.
 * <p>
 * Progress is measured in the machine's loaded ticks: {@link #loadedTicks} counts the ticks the machine's chunk was loaded while the batch ran, and
 * {@link #progressAt} is the count at the last new output. An unloaded machine's batch does not age, see {@link MachineBatches}.
 *
 * @param workshop    the workshop the batch belongs to
 * @param machine     the machine's position, in the board's dimension
 * @param purpose     what the results are for: an order, or the stock of a container
 * @param recipe      the machine recipe the batch runs, a copy of the tablet's recipe at the time it started
 * @param crafts      how many crafts the golem put into the machine, whole crafts only
 * @param collected   how many results of the batch the golems have taken out of the machine
 * @param loadedTicks the ticks the machine was loaded while the batch ran
 * @param progressAt  the loaded ticks at the last new output, or at the start
 * @param seen        the results the machine's output held when the batch last looked, see {@link #polled}: the output that was there before the batch
 *                    started is counted here at the start, so it is not progress
 */
public record MachineBatch(UUID workshop, GlobalPos machine, CraftPurpose purpose, MachineRecipe recipe, int crafts, int collected,
                           long loadedTicks, long progressAt, int seen) {

    /**
     * The most crafts one batch holds. A batch is at most this many whole crafts, the bound also guards decoding.
     */
    public static final int MAX_CRAFTS = 64;

    /**
     * The most results a batch collects: {@link #MAX_CRAFTS} crafts of the largest output stack a recipe holds.
     */
    public static final int MAX_COLLECTED = MAX_CRAFTS * MachineRecipe.MAX_OUTPUT_COUNT;

    /**
     * The saved form. The old batch state field is still read, so batches saved as STUCK load as waiting batches with their time limit and progress
     * starting anew.
     */
    private record SavedBatch(UUID workshop, GlobalPos machine, CraftPurpose purpose, MachineRecipe recipe, int crafts, int collected,
                              long loadedTicks, long progressAt, int seen, Optional<Integer> state) {
        MachineBatch toBatch() {
            boolean wasStuck = this.state.map(value -> value == 1).orElse(false);
            return new MachineBatch(this.workshop, this.machine, this.purpose, this.recipe, this.crafts, this.collected,
                    wasStuck ? 0L : this.loadedTicks, wasStuck ? 0L : this.progressAt, this.seen);
        }
    }

    public static final Codec<MachineBatch> CODEC = RecordCodecBuilder.<SavedBatch>create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("workshop").forGetter(SavedBatch::workshop),
            GlobalPos.CODEC.fieldOf("machine").forGetter(SavedBatch::machine),
            CraftPurpose.CODEC.fieldOf("purpose").forGetter(SavedBatch::purpose),
            MachineRecipe.CODEC.fieldOf("recipe").forGetter(SavedBatch::recipe),
            Codec.intRange(1, MAX_CRAFTS).fieldOf("crafts").forGetter(SavedBatch::crafts),
            Codec.intRange(0, MAX_COLLECTED).fieldOf("collected").forGetter(SavedBatch::collected),
            Codec.LONG.fieldOf("loaded_ticks").forGetter(SavedBatch::loadedTicks),
            Codec.LONG.fieldOf("progress_at").forGetter(SavedBatch::progressAt),
            Codec.intRange(0, MAX_COLLECTED).optionalFieldOf("seen", 0).forGetter(SavedBatch::seen),
            Codec.intRange(0, 1).optionalFieldOf("state").forGetter(SavedBatch::state)
    ).apply(instance, SavedBatch::new)).xmap(SavedBatch::toBatch,
            batch -> new SavedBatch(batch.workshop(), batch.machine(), batch.purpose(), batch.recipe(), batch.crafts(), batch.collected(),
                    batch.loadedTicks(), batch.progressAt(), batch.seen(), Optional.empty()));

    public MachineBatch {
        // Clamped where the batch is made, so every batch encodes; a bad value from a save is dropped when it loads, see Workshops
        crafts = Math.max(1, Math.min(MAX_CRAFTS, crafts));
        collected = Math.max(0, Math.min(MAX_COLLECTED, collected));
        loadedTicks = Math.max(0L, loadedTicks);
        progressAt = Math.max(0L, Math.min(progressAt, loadedTicks));
        seen = Math.max(0, Math.min(MAX_COLLECTED, seen));
    }

    /**
     * A batch that has just started: nothing collected, with its progress at the start. The output the machine held before the batch started is not
     * progress: it is the batch's {@code seen} at the start.
     *
     * @param outputBefore the results the machine's output held when the batch started
     * @return the batch of the crafts put into the machine now
     */
    public static MachineBatch started(UUID workshop, GlobalPos machine, CraftPurpose purpose, MachineRecipe recipe, int crafts, int outputBefore) {
        return new MachineBatch(workshop, machine, purpose, recipe, crafts, 0, 0L, 0L, outputBefore);
    }

    /**
     * @return the batch that starts with nothing in the machine's output, see {@link #started(UUID, GlobalPos, CraftPurpose, MachineRecipe, int, int)}
     */
    public static MachineBatch started(UUID workshop, GlobalPos machine, CraftPurpose purpose, MachineRecipe recipe, int crafts) {
        return started(workshop, machine, purpose, recipe, crafts, 0);
    }

    /**
     * The batch as the machine's output looked when a golem or the poll looked at it. New output is a sign of progress: it moves the progress to now.
     * Output that went away (taken by a player or a golem) is not progress and does not count as new later: the batch keeps the most it has seen until
     * a collection takes it from {@link #seen}.
     *
     * @param loadedNow the loaded ticks of the batch now
     * @param output    the results of the batch's kind the machine's output holds now
     * @return the batch with the loaded ticks, the seen output and its progress
     */
    public MachineBatch polled(long loadedNow, int output) {
        boolean newOutput = output > this.seen;
        long progress = newOutput ? loadedNow : this.progressAt;
        int seen = Math.max(this.seen, Math.max(0, Math.min(MAX_COLLECTED, output)));
        return new MachineBatch(this.workshop, this.machine, this.purpose, this.recipe, this.crafts, this.collected, loadedNow, progress, seen);
    }

    /**
     * @return how many results the batch still owes its purpose: the results of its crafts, less those collected. Never negative. This is the
     * batch's claim on the stock or the order, see {@link OrderAccounting}.
     */
    public int claim() {
        return Math.max(0, this.crafts * this.recipe.result().getCount() - this.collected);
    }

    /**
     * Collecting is progress only if it takes more than the batch saw: then the machine made results since the last look, so the batch makes
     * progress now. Collecting what it saw is not progress: the output the batch has seen goes down by the same, and the progress stays as it was.
     *
     * @param moved     how many results were taken out of the machine
     * @param loadedNow the loaded ticks of the batch now
     * @return the batch with the results collected
     */
    public MachineBatch withCollected(int moved, long loadedNow) {
        boolean newOutput = moved > this.seen;
        long progress = newOutput ? loadedNow : this.progressAt;
        return new MachineBatch(this.workshop, this.machine, this.purpose, this.recipe, this.crafts, this.collected + moved, this.loadedTicks,
                progress, Math.max(0, this.seen - moved));
    }

    /**
     * @return the batch with the loaded ticks moved on by the ticks
     */
    public MachineBatch withLoadedTicks(long newLoadedTicks) {
        return new MachineBatch(this.workshop, this.machine, this.purpose, this.recipe, this.crafts, this.collected, newLoadedTicks, this.progressAt,
                this.seen);
    }
}
