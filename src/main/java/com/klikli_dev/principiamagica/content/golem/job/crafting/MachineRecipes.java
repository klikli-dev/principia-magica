// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopParts;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;

import java.util.Optional;

/**
 * Checks a machine recipe against the rules a golem relies on: its block is a machine block (see {@link WorkshopParts#isMachineType}), it has one to
 * {@link MachineRecipe#MAX_INPUTS} inputs, and it has an output. A recipe that fails a check is never written on a tablet, and a tablet whose block is
 * no longer a machine makes nothing.
 */
public final class MachineRecipes {

    /**
     * Why a machine recipe is not valid. The ordinals are not saved: a recipe that fails is refused, not stored.
     */
    public enum Problem {
        /** The block id names no block of the game. */
        UNKNOWN_BLOCK,
        /** The block is not a machine block: it is not allowed by the machine tag, or is denied. */
        NOT_A_MACHINE,
        /** The recipe has no input. */
        NO_INPUTS,
        /** The recipe has more inputs than a machine takes. */
        TOO_MANY_INPUTS,
        /** The recipe has no output. */
        NO_OUTPUT
    }

    private MachineRecipes() {
    }

    /**
     * @return the first problem of the recipe, or empty if it is valid. Looks only at the recipe, never at a level, so it is the same on every server.
     */
    public static Optional<Problem> problem(MachineRecipe recipe) {
        if (!BuiltInRegistries.BLOCK.containsKey(recipe.block())) {
            return Optional.of(Problem.UNKNOWN_BLOCK);
        }

        Block block = BuiltInRegistries.BLOCK.getValue(recipe.block());
        if (!WorkshopParts.isMachineType(block.defaultBlockState())) {
            return Optional.of(Problem.NOT_A_MACHINE);
        }

        if (recipe.inputs().isEmpty()) {
            return Optional.of(Problem.NO_INPUTS);
        }

        if (recipe.inputs().size() > MachineRecipe.MAX_INPUTS) {
            return Optional.of(Problem.TOO_MANY_INPUTS);
        }

        if (recipe.output().isEmpty()) {
            return Optional.of(Problem.NO_OUTPUT);
        }

        return Optional.empty();
    }
}
