// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopParts;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

import java.util.Optional;

/**
 * Checks a machine recipe against the rules a golem relies on: its block exists and is not denied (see {@link WorkshopParts#isDenied}), it has one to
 * {@link MachineRecipe#MAX_INPUTS} inputs, each an item with a count in range, it has an output, and its optional time limit is in range if it has
 * one: no time limit waits forever.
 * <p>
 * The block check cannot see whether a block exposes an item capability: that needs a level, see {@link WorkshopParts#canMark}. So a block that is
 * neither allowed nor denied passes here, and is marked only where the workshop can see the capability. A recipe that fails a check is never written
 * on a tablet, and a recipe that fails when it is used makes nothing.
 */
public final class MachineRecipes {

    /**
     * Why a machine recipe is not valid. The ordinals are not saved: a recipe that fails is refused, not stored.
     */
    public enum Problem {
        /** The block id names no block of the game. */
        UNKNOWN_BLOCK,
        /** The block is denied as a machine: a chest, a hopper, or a block that moves items on its own. */
        DENIED_BLOCK,
        /** The recipe has no input. */
        NO_INPUTS,
        /** The recipe has more inputs than a machine takes. */
        TOO_MANY_INPUTS,
        /** An input has no item, or a count out of range. */
        BAD_INPUT,
        /** The recipe has no output. */
        NO_OUTPUT,
        /** The time limit is out of range. */
        TIME_LIMIT_OUT_OF_RANGE
    }

    private MachineRecipes() {
    }

    /**
     * A draft is a machine form that is still being written: its block, counts and time limit are right, but it has no input or no output yet. A
     * tablet keeps a draft, so the player can finish it, and the screen says what is missing, see {@link #problem}. A draft is never used.
     *
     * @return true if the recipe is valid, or only lacks its inputs or its output
     */
    public static boolean isDraft(MachineRecipe recipe) {
        Optional<Problem> problem = problem(recipe);
        return problem.isEmpty() || problem.get() == Problem.NO_INPUTS || problem.get() == Problem.NO_OUTPUT;
    }

    /**
     * @return the first problem of the recipe, or empty if it is valid. Looks only at the recipe, never at a level, so it is the same on every server.
     */
    public static Optional<Problem> problem(MachineRecipe recipe) {
        if (!BuiltInRegistries.BLOCK.containsKey(recipe.block())) {
            return Optional.of(Problem.UNKNOWN_BLOCK);
        }

        Block block = BuiltInRegistries.BLOCK.getValue(recipe.block());
        if (WorkshopParts.isDenied(block.defaultBlockState())) {
            return Optional.of(Problem.DENIED_BLOCK);
        }

        if (recipe.inputs().isEmpty()) {
            return Optional.of(Problem.NO_INPUTS);
        }

        if (recipe.inputs().size() > MachineRecipe.MAX_INPUTS) {
            return Optional.of(Problem.TOO_MANY_INPUTS);
        }

        for (MachineRecipe.Input input : recipe.inputs()) {
            if (input.item().isEmpty() || input.count() < 1 || input.count() > MachineRecipe.MAX_INPUT_COUNT) {
                return Optional.of(Problem.BAD_INPUT);
            }
        }

        if (recipe.output().isEmpty() || recipe.output().getCount() > MachineRecipe.MAX_OUTPUT_COUNT) {
            return Optional.of(Problem.NO_OUTPUT);
        }

        if (recipe.timeLimit().isPresent() && (recipe.timeLimit().get() < 1 || recipe.timeLimit().get() > MachineRecipe.MAX_TIME_LIMIT)) {
            return Optional.of(Problem.TIME_LIMIT_OUT_OF_RANGE);
        }

        return Optional.empty();
    }
}
