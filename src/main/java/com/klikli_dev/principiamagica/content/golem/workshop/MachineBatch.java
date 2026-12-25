// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPurpose;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import io.netty.handler.codec.DecoderException;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Locale;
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
 * @param workshop   the workshop the batch belongs to
 * @param machine    the machine's position, in the board's dimension
 * @param purpose    what the results are for: an order, or the stock of a container
 * @param recipe     the machine recipe the batch runs, a copy of the tablet's recipe at the time it started
 * @param crafts     how many crafts the golem put into the machine, whole crafts only
 * @param collected  how many results of the batch the golems have taken out of the machine
 * @param loadedTicks the ticks the machine was loaded while the batch ran
 * @param progressAt the loaded ticks at the last new output, or at the start
 * @param state      whether the machine is making progress, see {@link State}
 * @param seen       the results the machine's output held when the batch last looked, see {@link #polled}: the output that was there before the batch
 *                   started is counted here at the start, so it is not progress
 */
public record MachineBatch(UUID workshop, GlobalPos machine, CraftPurpose purpose, MachineRecipe recipe, int crafts, int collected,
                           long loadedTicks, long progressAt, State state, int seen) {

    /**
     * The most crafts one batch holds. A batch is at most this many whole crafts, the bound also guards decoding.
     */
    public static final int MAX_CRAFTS = 64;

    /**
     * The most results a batch collects: {@link #MAX_CRAFTS} crafts of the largest output stack a recipe holds.
     */
    public static final int MAX_COLLECTED = MAX_CRAFTS * MachineRecipe.MAX_OUTPUT_COUNT;

    /**
     * The state of a batch. The ordinals are saved: append only.
     */
    public enum State {
        /**
         * The machine is making its results: the batch waits for them, and the golems leave it alone until they are there.
         */
        RUNNING,
        /**
         * No new result came within the batch's time limit, while the machine was loaded. Nothing more goes in until the player clears the batch, or
         * a result comes out: then the batch is running again.
         */
        STUCK;

        public static final Codec<State> CODEC = Codec.intRange(0, values().length - 1).xmap(index -> values()[index], State::ordinal);

        /**
         * The state on the wire, by its ordinal. An ordinal that is no state is rejected with a {@link DecoderException}.
         */
        public static final StreamCodec<ByteBuf, State> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(ordinal -> ofOrdinal(ordinal, values()), State::ordinal);

        private static State ofOrdinal(int ordinal, State[] states) {
            if (ordinal < 0 || ordinal >= states.length) {
                throw new DecoderException("No batch state " + ordinal);
            }
            return states[ordinal];
        }

        /**
         * @return the translation key's name part, lower case
         */
        public String key() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    public static final Codec<MachineBatch> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("workshop").forGetter(MachineBatch::workshop),
            GlobalPos.CODEC.fieldOf("machine").forGetter(MachineBatch::machine),
            CraftPurpose.CODEC.fieldOf("purpose").forGetter(MachineBatch::purpose),
            MachineRecipe.CODEC.fieldOf("recipe").forGetter(MachineBatch::recipe),
            Codec.intRange(1, MAX_CRAFTS).fieldOf("crafts").forGetter(MachineBatch::crafts),
            Codec.intRange(0, MAX_COLLECTED).fieldOf("collected").forGetter(MachineBatch::collected),
            Codec.LONG.fieldOf("loaded_ticks").forGetter(MachineBatch::loadedTicks),
            Codec.LONG.fieldOf("progress_at").forGetter(MachineBatch::progressAt),
            State.CODEC.fieldOf("state").forGetter(MachineBatch::state),
            Codec.intRange(0, MAX_COLLECTED).optionalFieldOf("seen", 0).forGetter(MachineBatch::seen)
    ).apply(instance, MachineBatch::new));

    /**
     * The time a machine may go without new output, when the recipe names no time limit: 60 seconds. Not multiplied by the crafts: the limit is the time
     * without new output, and a longer batch makes its results in the same steps.
     */
    public static final long DEFAULT_LIMIT_TICKS = 60L * 20L;

    public MachineBatch {
        // Clamped where the batch is made, so every batch encodes; a bad value from a save is dropped when it loads, see Workshops
        crafts = Math.max(1, Math.min(MAX_CRAFTS, crafts));
        collected = Math.max(0, Math.min(MAX_COLLECTED, collected));
        loadedTicks = Math.max(0L, loadedTicks);
        progressAt = Math.max(0L, Math.min(progressAt, loadedTicks));
        state = state == null ? State.RUNNING : state;
        seen = Math.max(0, Math.min(MAX_COLLECTED, seen));
    }

    /**
     * A batch that has just started: nothing collected, running, with its progress at the start. The output the machine held before the batch
     * started is not progress: it is the batch's {@code seen} at the start.
     *
     * @param outputBefore the results the machine's output held when the batch started
     * @return the batch of the crafts put into the machine now
     */
    public static MachineBatch started(UUID workshop, GlobalPos machine, CraftPurpose purpose, MachineRecipe recipe, int crafts, int outputBefore) {
        return new MachineBatch(workshop, machine, purpose, recipe, crafts, 0, 0L, 0L, State.RUNNING, outputBefore);
    }

    /**
     * @return the batch that starts with nothing in the machine's output, see {@link #started(UUID, GlobalPos, CraftPurpose, MachineRecipe, int, int)}
     */
    public static MachineBatch started(UUID workshop, GlobalPos machine, CraftPurpose purpose, MachineRecipe recipe, int crafts) {
        return started(workshop, machine, purpose, recipe, crafts, 0);
    }

    /**
     * @return the ticks the machine may go without new output: the recipe's time limit in seconds, else {@link #DEFAULT_LIMIT_TICKS}
     */
    public long limitTicks() {
        return this.recipe.timeLimit().map(seconds -> seconds * 20L).orElse(DEFAULT_LIMIT_TICKS);
    }

    /**
     * The batch as the machine's output looked when a golem or the poll looked at it. New output is a sign of progress: it moves the progress to now
     * and ends a stuck batch. Output that went away (taken by a player or a golem) is not progress and does not count as new later. Without new
     * output for longer than {@link #limitTicks} of loaded time, the batch is stuck.
     *
     * @param loadedNow the loaded ticks of the batch now
     * @param output    the results of the batch's kind the machine's output holds now
     * @return the batch with the loaded ticks, the seen output and the state
     */
    public MachineBatch polled(long loadedNow, int output) {
        return polled(loadedNow, output, false);
    }

    /**
     * The batch as {@link #polled(long, int)} looks, with the machine's fuel state. A machine that waits for fuel owes no output for the time it waits:
     * its progress moves to now and its state is running, so the time limit starts anew when the fuel arrives, and the order shows that the machine
     * is making results at once. A machine that has fuel and gives no output still becomes stuck after the limit.
     *
     * @param loadedNow     the loaded ticks of the batch now
     * @param output        the results of the batch's kind the machine's output holds now
     * @param waitsForFuel  whether the machine waits for fuel, see {@link com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting#waitsForFuel}
     * @return the batch with the loaded ticks, the seen output and the state
     */
    public MachineBatch polled(long loadedNow, int output, boolean waitsForFuel) {
        boolean newOutput = output > this.seen;
        boolean running = newOutput || waitsForFuel;
        long progress = running ? loadedNow : this.progressAt;
        State newState = running ? State.RUNNING : this.state;
        if (newState == State.RUNNING && loadedNow - progress > this.limitTicks()) {
            newState = State.STUCK;
        }
        return new MachineBatch(this.workshop, this.machine, this.purpose, this.recipe, this.crafts, this.collected, loadedNow, progress,
                newState, Math.max(0, Math.min(MAX_COLLECTED, output)));
    }

    /**
     * @return how many results the batch still owes its purpose: the results of its crafts, less those collected. Never negative. This is the
     * batch's claim on the stock or the order, see {@link OrderAccounting}.
     */
    public int claim() {
        return Math.max(0, this.crafts * this.recipe.result().getCount() - this.collected);
    }

    /**
     * @return the results one craft gives out
     */
    public int resultsPerCraft() {
        return Math.max(1, this.recipe.result().getCount());
    }

    /**
     * Collecting is progress only if it takes more than the batch saw: then the machine made results since the last look, so the batch makes
     * progress now and runs again, even if it was stuck. Collecting what it saw is not progress: the output the batch has seen goes down by the
     * same, and the progress and the state stay as they were. A stuck batch stays stuck until new output comes.
     *
     * @param moved     how many results were taken out of the machine
     * @param loadedNow the loaded ticks of the batch now
     * @return the batch with the results collected
     */
    public MachineBatch withCollected(int moved, long loadedNow) {
        boolean newOutput = moved > this.seen;
        long progress = newOutput ? loadedNow : this.progressAt;
        State newState = newOutput ? State.RUNNING : this.state;
        return new MachineBatch(this.workshop, this.machine, this.purpose, this.recipe, this.crafts, this.collected + moved, this.loadedTicks,
                progress, newState, Math.max(0, this.seen - moved));
    }

    /**
     * @return the batch with the loaded ticks moved on by the ticks, and the state
     */
    public MachineBatch withLoadedTicks(long newLoadedTicks, State newState) {
        return new MachineBatch(this.workshop, this.machine, this.purpose, this.recipe, this.crafts, this.collected, newLoadedTicks, this.progressAt,
                newState, this.seen);
    }
}
