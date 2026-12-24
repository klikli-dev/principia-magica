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
 */
public record MachineBatch(UUID workshop, GlobalPos machine, CraftPurpose purpose, MachineRecipe recipe, int crafts, int collected,
                           long loadedTicks, long progressAt, State state) {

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
            State.CODEC.fieldOf("state").forGetter(MachineBatch::state)
    ).apply(instance, MachineBatch::new));

    public MachineBatch {
        // Clamped where the batch is made, so every batch encodes; a bad value from a save is dropped when it loads, see Workshops
        crafts = Math.max(1, Math.min(MAX_CRAFTS, crafts));
        collected = Math.max(0, Math.min(MAX_COLLECTED, collected));
        loadedTicks = Math.max(0L, loadedTicks);
        progressAt = Math.max(0L, Math.min(progressAt, loadedTicks));
        state = state == null ? State.RUNNING : state;
    }

    /**
     * A batch that has just started: nothing collected, running, with its progress at the start.
     *
     * @return the batch of the crafts put into the machine now
     */
    public static MachineBatch started(UUID workshop, GlobalPos machine, CraftPurpose purpose, MachineRecipe recipe, int crafts) {
        return new MachineBatch(workshop, machine, purpose, recipe, crafts, 0, 0L, 0L, State.RUNNING);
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
     * @return the batch with the results collected, one more of them, and the progress moved to now: a new output is a sign of progress
     */
    public MachineBatch withCollected(int moved) {
        return new MachineBatch(this.workshop, this.machine, this.purpose, this.recipe, this.crafts, this.collected + moved, this.loadedTicks,
                this.loadedTicks, State.RUNNING);
    }

    /**
     * @return the batch with the loaded ticks moved on by the ticks, and the state
     */
    public MachineBatch withLoadedTicks(long newLoadedTicks, State newState) {
        return new MachineBatch(this.workshop, this.machine, this.purpose, this.recipe, this.crafts, this.collected, newLoadedTicks, this.progressAt,
                newState);
    }
}
