// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipe;
import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipes;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Applies one {@link MachineTabletAction} to a machine form. Pure: it reads the form and the level, and returns the form the edit leaves.
 * <p>
 * A refused edit returns the form as it was, so the caller writes nothing. An edit returns a draft or a valid form, see {@link MachineRecipes#isDraft}:
 * the block, the counts and the time limit are checked here, and the inputs and output may be missing until the player fills them. The empty form
 * means the tablet holds no machine form.
 * <p>
 * A vanilla cooker (furnace, blast furnace, smoker) gets its output filled in from the vanilla recipe when its machine and its first input are set and
 * the output is empty, see {@link MachineBatches#vanillaResult}.
 */
public final class MachineTabletEdits {

    private MachineTabletEdits() {
    }

    /**
     * @param level   the level the tie and the vanilla recipes are read from
     * @param current the machine form the tablet holds now, empty if it holds none
     * @param action  the edit
     * @return the machine form after the edit: empty if the edit clears it, else the form, or {@code current} if the edit is refused
     */
    public static Optional<MachineRecipe> apply(Level level, Optional<MachineRecipe> current, MachineTabletAction action) {
        return switch (action.kind()) {
            case CLEAR -> Optional.empty();
            case SET_MACHINE -> setMachine(level, current, action.stack());
            case SET_INPUT -> current.map(form -> setInput(level, form, action.index(), action.stack()));
            case CLEAR_INPUT -> current.map(form -> clearInput(form, action.index()));
            case SET_INPUT_COUNT -> current.map(form -> setInputCount(form, action.index(), action.amount()));
            case SET_OUTPUT -> current.map(form -> setOutput(level, form, action.stack()));
            case SET_OUTPUT_COUNT -> current.map(form -> setOutputCount(form, action.amount()));
            case SET_TIME_LIMIT -> current.map(form -> setTimeLimit(form, action.amount()));
            case SET_TIE -> current.map(form -> setTie(level, form, action.pos()));
            case CLEAR_TIE -> current.map(form -> withTie(form, Optional.empty()));
            case NONE -> current;
        };
    }

    /**
     * Sets the block of the machine. A machine that is new takes no inputs: its block is all there is. A tie to a different block is dropped.
     */
    private static Optional<MachineRecipe> setMachine(Level level, Optional<MachineRecipe> current, ItemStack blockItem) {
        Optional<Identifier> block = blockOf(blockItem);
        if (block.isEmpty()) {
            return current;
        }

        Optional<BlockPos> tie = current.filter(form -> form.block().equals(block.get())).flatMap(MachineRecipe::tied);
        return machine(level, current, block.get(), tie);
    }

    /**
     * The machine a tablet is pointed at, see {@link RecipeTabletItem#useOn}: the block at the position is the machine's block, and the machine is tied to
     * the position if the player sneaked, or untied, so any machine of the block will do.
     *
     * @param level   the level the block is read from
     * @param current the machine form the tablet holds now, empty if it holds none
     * @param pos     the position of the block that is pointed at
     * @param tie     true to tie the machine to the position
     * @return the machine form after the point, or {@code current} if the form is refused
     */
    public static Optional<MachineRecipe> pointAt(Level level, Optional<MachineRecipe> current, BlockPos pos, boolean tie) {
        Identifier block = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock());
        return machine(level, current, block, tie ? Optional.of(pos.immutable()) : Optional.empty());
    }

    /**
     * The machine of the block with the tie: the inputs, output and time limit of the current form are kept, and the block is the new one.
     */
    private static Optional<MachineRecipe> machine(Level level, Optional<MachineRecipe> current, Identifier block, Optional<BlockPos> tie) {
        MachineRecipe base = current.orElse(new MachineRecipe(block, List.of(), ItemStack.EMPTY, Optional.empty(), Optional.empty()));
        MachineRecipe next = new MachineRecipe(block, base.inputs(), base.output(), base.timeLimit(), tie);
        return accepted(next, current, level);
    }

    /**
     * Sets the input at the index to the item, keeping its count, or appends it at the index one past the last input.
     */
    private static MachineRecipe setInput(Level level, MachineRecipe form, int index, ItemStack item) {
        if (item.isEmpty() || index < 0 || index > form.inputs().size() || index >= MachineRecipe.MAX_INPUTS) {
            return form;
        }

        List<MachineRecipe.Input> inputs = new ArrayList<>(form.inputs());
        if (index < inputs.size()) {
            inputs.set(index, new MachineRecipe.Input(item, inputs.get(index).count()));
        } else {
            inputs.add(new MachineRecipe.Input(item, 1));
        }

        return fillOutput(level, withInputs(form, inputs));
    }

    private static MachineRecipe clearInput(MachineRecipe form, int index) {
        if (index < 0 || index >= form.inputs().size()) {
            return form;
        }

        List<MachineRecipe.Input> inputs = new ArrayList<>(form.inputs());
        inputs.remove(index);
        return withInputs(form, inputs);
    }

    private static MachineRecipe setInputCount(MachineRecipe form, int index, int count) {
        if (index < 0 || index >= form.inputs().size() || count < 1 || count > MachineRecipe.MAX_INPUT_COUNT) {
            return form;
        }

        List<MachineRecipe.Input> inputs = new ArrayList<>(form.inputs());
        inputs.set(index, new MachineRecipe.Input(inputs.get(index).item(), count));
        return withInputs(form, inputs);
    }

    /**
     * Sets the output to the item, keeping its count or taking one; an empty stack clears it.
     */
    private static MachineRecipe setOutput(Level level, MachineRecipe form, ItemStack item) {
        if (item.isEmpty()) {
            return new MachineRecipe(form.block(), form.inputs(), ItemStack.EMPTY, form.timeLimit(), form.tied());
        }

        int count = form.output().isEmpty() ? 1 : form.output().getCount();
        return new MachineRecipe(form.block(), form.inputs(), item.copyWithCount(count), form.timeLimit(), form.tied());
    }

    private static MachineRecipe setOutputCount(MachineRecipe form, int count) {
        if (form.output().isEmpty() || count < 1 || count > MachineRecipe.MAX_OUTPUT_COUNT) {
            return form;
        }

        return new MachineRecipe(form.block(), form.inputs(), form.output().copyWithCount(count), form.timeLimit(), form.tied());
    }

    /**
     * Sets the time limit: zero is no time limit, otherwise the seconds, in range.
     */
    private static MachineRecipe setTimeLimit(MachineRecipe form, int seconds) {
        if (seconds < 0 || seconds > MachineRecipe.MAX_TIME_LIMIT) {
            return form;
        }

        return new MachineRecipe(form.block(), form.inputs(), form.output(), seconds == 0 ? Optional.empty() : Optional.of(seconds), form.tied());
    }

    /**
     * Ties the machine to the position, which must hold a block of the machine's block.
     */
    private static MachineRecipe setTie(Level level, MachineRecipe form, Optional<BlockPos> pos) {
        if (pos.isEmpty() || !level.hasChunkAt(pos.get())) {
            return form;
        }

        Identifier at = BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos.get()).getBlock());
        return at.equals(form.block()) ? withTie(form, pos) : form;
    }

    private static MachineRecipe withTie(MachineRecipe form, Optional<BlockPos> tied) {
        return new MachineRecipe(form.block(), form.inputs(), form.output(), form.timeLimit(), tied);
    }

    private static MachineRecipe withInputs(MachineRecipe form, List<MachineRecipe.Input> inputs) {
        return new MachineRecipe(form.block(), inputs, form.output(), form.timeLimit(), form.tied());
    }

    /**
     * A vanilla cooker's output is filled in from its recipe while the output is empty. Nothing changes if there is no such recipe.
     */
    private static MachineRecipe fillOutput(Level level, MachineRecipe form) {
        if (!form.output().isEmpty()) {
            return form;
        }

        return MachineBatches.vanillaResult(level, form)
                .map(result -> new MachineRecipe(form.block(), form.inputs(), result, form.timeLimit(), form.tied()))
                .orElse(form);
    }

    /**
     * @return the form if it is a draft or valid, see {@link MachineRecipes#isDraft}, else the current form
     */
    private static Optional<MachineRecipe> accepted(MachineRecipe next, Optional<MachineRecipe> current, Level level) {
        MachineRecipe filled = fillOutput(level, next);
        return MachineRecipes.isDraft(filled) ? Optional.of(filled) : current;
    }

    /**
     * @return the id of the block the block item places, or empty if the stack is not a block item
     */
    public static Optional<Identifier> blockOf(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem item)) {
            return Optional.empty();
        }

        return Optional.of(BuiltInRegistries.BLOCK.getKey(item.getBlock()));
    }
}
