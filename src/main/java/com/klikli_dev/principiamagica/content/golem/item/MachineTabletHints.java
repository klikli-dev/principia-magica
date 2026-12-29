// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.golem.job.crafting.MachineRecipes;

/**
 * The words that say what a machine form is missing, one per problem: the tablet screen shows them, and so does the tablet's tooltip. Every problem of
 * {@link MachineRecipes.Problem} has its own key, so the screen never shows an empty line for a form that is refused.
 */
public final class MachineTabletHints {

    private MachineTabletHints() {
    }

    /**
     * @return the language key of the words that say what the problem is, and how to fix it
     */
    public static String keyOf(MachineRecipes.Problem problem) {
        return switch (problem) {
            case UNKNOWN_BLOCK -> "gui.principiamagica.recipe_tablet.machine.problem.unknown_block";
            case DENIED_BLOCK -> "gui.principiamagica.recipe_tablet.machine.problem.denied_block";
            case NO_INPUTS -> "gui.principiamagica.recipe_tablet.machine.problem.no_inputs";
            case TOO_MANY_INPUTS -> "gui.principiamagica.recipe_tablet.machine.problem.too_many_inputs";
            case BAD_INPUT -> "gui.principiamagica.recipe_tablet.machine.problem.bad_input";
            case NO_OUTPUT -> "gui.principiamagica.recipe_tablet.machine.problem.no_output";
            case TIME_LIMIT_OUT_OF_RANGE -> "gui.principiamagica.recipe_tablet.machine.problem.time_limit";
        };
    }

    /**
     * The words the screen shows for a missing machine: there is no machine form until a machine is set.
     */
    public static final String NO_MACHINE_KEY = "gui.principiamagica.recipe_tablet.machine.problem.no_machine";

    /**
     * The words the screen shows when the output is not what the vanilla recipe gives for the first input.
     */
    public static final String MISMATCH_KEY = "gui.principiamagica.recipe_tablet.machine.hint.mismatch";
}
