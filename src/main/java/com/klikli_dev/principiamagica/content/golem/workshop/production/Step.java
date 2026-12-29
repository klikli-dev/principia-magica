// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import java.util.List;

/**
 * One step of a plan: one recipe, run for a number of crafts. A step takes the items it consumes, makes the items it produces, and waits for the
 * steps it depends on.
 *
 * @param recipe   the name of the method, see {@link Method#id}
 * @param machine  true if a machine runs the step, false if a golem crafts it
 * @param crafts   how many crafts the step runs
 * @param level    the depth of the step: 1 for the final recipe, one more for each recipe below it, see {@link ProductionPlan#depth}
 * @param consumes the items the step takes, per exact item, summed over its crafts
 * @param produces the items the step makes, the result and the remainders, per exact item, summed over its crafts
 * @param after    the indices of the steps whose items this step takes, all before this step in the plan, ascending
 */
public record Step(String recipe, boolean machine, int crafts, int level, List<Amount> consumes, List<Amount> produces, List<Integer> after) {

    public static final Codec<Step> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ProductionCodecs.text(ProductionLimits.MAX_ID).fieldOf("recipe").forGetter(Step::recipe),
            Codec.BOOL.optionalFieldOf("machine", false).forGetter(Step::machine),
            Codec.intRange(1, ProductionLimits.MAX_CRAFTS).fieldOf("crafts").forGetter(Step::crafts),
            Codec.intRange(1, ProductionLimits.MAX_DEPTH).fieldOf("level").forGetter(Step::level),
            ProductionCodecs.bounded(Amount.CODEC, ProductionLimits.MAX_STEP_KINDS).fieldOf("consumes").forGetter(Step::consumes),
            ProductionCodecs.bounded(Amount.CODEC, ProductionLimits.MAX_STEP_KINDS).fieldOf("produces").forGetter(Step::produces),
            ProductionCodecs.bounded(Codec.intRange(0, ProductionLimits.MAX_STEPS - 1), ProductionLimits.MAX_STEPS).optionalFieldOf("after", List.of())
                    .forGetter(Step::after)
    ).apply(instance, Step::new));

    public Step {
        recipe = recipe == null ? "" : recipe;
        consumes = List.copyOf(consumes == null ? List.of() : consumes);
        produces = List.copyOf(produces == null ? List.of() : produces);
        after = List.copyOf(after == null ? List.of() : after);
    }
}
