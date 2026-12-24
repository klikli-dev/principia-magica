// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The machine form of a Recipe Tablet: a machine block, the items one craft puts into it, and what one craft gives out of it. The golem feeds the
 * machine and comes back for the output, so the machine does the work while the golem is elsewhere, see {@link WorkshopRecipe}.
 * <p>
 * The machine is named by its block: any marked machine of that block in the workshop is used, unless the tablet is tied to one position. Outputs
 * are matched by item and components, as the results of a crafting recipe are.
 * <p>
 * Limits: the constructor clamps what it can make safe to save (counts and the output's count), so every recipe made in code encodes. Values that
 * come from the network or from a save are kept as they are, and {@link MachineRecipes#problem} refuses them when they are used, so a bad value never
 * fails a save.
 *
 * @param block     the id of the machine's block, such as {@code minecraft:furnace}
 * @param inputs    what one craft puts in: one to {@link #MAX_INPUTS} entries, each with its count
 * @param output    what one craft gives out, a stack of at least one
 * @param timeLimit the seconds the machine may go without new output before the batch is stuck, or empty for the default
 * @param tied      the position of the one machine the tablet uses, or empty for any machine of the block
 */
public record MachineRecipe(Identifier block, List<Input> inputs, ItemStack output, Optional<Integer> timeLimit, Optional<BlockPos> tied)
        implements WorkshopRecipe {

    /**
     * The most inputs a machine recipe holds: the cells a machine has, at most.
     */
    public static final int MAX_INPUTS = 9;

    /**
     * The most a single input counts per craft: the largest stack.
     */
    public static final int MAX_INPUT_COUNT = 64;

    /**
     * The most a single output stack counts: the largest stack a save holds.
     */
    public static final int MAX_OUTPUT_COUNT = 99;

    /**
     * The longest time limit a recipe holds, in seconds.
     */
    public static final int MAX_TIME_LIMIT = 3600;

    /**
     * One input of a craft: an item, with its components, and how many of it one craft takes.
     *
     * @param item  the item, a stack of one
     * @param count how many of the item one craft takes, at least one
     */
    public record Input(ItemStack item, int count) {

        public static final Codec<Input> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ItemStack.OPTIONAL_CODEC.fieldOf("item").forGetter(Input::item),
                Codec.intRange(1, MAX_INPUT_COUNT).fieldOf("count").forGetter(Input::count)
        ).apply(instance, Input::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, Input> STREAM_CODEC = StreamCodec.composite(
                ItemStack.OPTIONAL_STREAM_CODEC, Input::item,
                ByteBufCodecs.VAR_INT, Input::count,
                Input::new
        );

        public Input {
            item = item == null || item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1);
            count = Math.max(1, Math.min(MAX_INPUT_COUNT, count));
        }

        /**
         * Stacks compare by item and components, see {@link ItemStack#isSameItemSameComponents}: a record of stacks compares by identity otherwise.
         */
        @Override
        public boolean equals(Object other) {
            return other instanceof Input that && this.count == that.count && ItemStack.isSameItemSameComponents(this.item, that.item);
        }

        @Override
        public int hashCode() {
            return Objects.hash(this.item.getItem(), this.count);
        }
    }

    public static final Codec<MachineRecipe> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("block").forGetter(MachineRecipe::block),
            Input.CODEC.listOf().fieldOf("inputs").forGetter(MachineRecipe::inputs),
            ItemStack.OPTIONAL_CODEC.fieldOf("output").forGetter(MachineRecipe::output),
            Codec.INT.optionalFieldOf("time_limit").forGetter(MachineRecipe::timeLimit),
            BlockPos.CODEC.optionalFieldOf("tied").forGetter(MachineRecipe::tied)
    ).apply(instance, MachineRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, MachineRecipe> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, MachineRecipe::block,
            Input.STREAM_CODEC.apply(ByteBufCodecs.list(MAX_INPUTS * 8)), MachineRecipe::inputs,
            ItemStack.OPTIONAL_STREAM_CODEC, MachineRecipe::output,
            ByteBufCodecs.optional(ByteBufCodecs.VAR_INT), MachineRecipe::timeLimit,
            ByteBufCodecs.optional(BlockPos.STREAM_CODEC), MachineRecipe::tied,
            MachineRecipe::new
    );

    public MachineRecipe {
        inputs = List.copyOf(inputs == null ? List.of() : inputs);
        output = output == null || output.isEmpty() ? ItemStack.EMPTY : output.copyWithCount(Math.min(MAX_OUTPUT_COUNT, output.getCount()));
        timeLimit = timeLimit == null ? Optional.empty() : timeLimit;
        tied = tied == null ? Optional.empty() : tied.map(BlockPos::immutable);
    }

    /**
     * The output compares by item and components, and the inputs by their own equality, see {@link Input#equals}, so a recipe saved and loaded is equal.
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof MachineRecipe that
                && this.block.equals(that.block)
                && this.inputs.equals(that.inputs)
                && ItemStack.matches(this.output, that.output)
                && this.timeLimit.equals(that.timeLimit)
                && this.tied.equals(that.tied);
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.block, this.inputs, this.output.getItem(), this.timeLimit, this.tied);
    }

    /**
     * @return what one craft gives out: the output
     */
    @Override
    public ItemStack result() {
        return this.output;
    }

    /**
     * @return true if the recipe has no inputs and no output: a form that is never valid, see {@link MachineRecipes#problem}
     */
    @Override
    public boolean isBlank() {
        return this.inputs.isEmpty() && this.output.isEmpty();
    }

    /**
     * Each input is one cell that takes its item, with its components, and as many items per craft as its count. Empty if the recipe is not valid,
     * see {@link MachineRecipes#problem}.
     */
    @Override
    public Optional<List<Cell>> ingredientCells(ServerLevel level) {
        if (MachineRecipes.problem(this).isPresent()) {
            return Optional.empty();
        }

        return Optional.of(this.inputs.stream()
                .map(input -> new Cell(stack -> ItemStack.isSameItemSameComponents(stack, input.item()), input.item(), input.count()))
                .toList());
    }

    /**
     * Machine runs are not started by the golems yet: the orders, the previews and the craftables count the recipe, and the choice of runs skips it.
     * The golems start machine runs when the machine batches are run, see PRINCIPIA-74 part 2.
     */
    @Override
    public boolean golemRuns() {
        return false;
    }
}
