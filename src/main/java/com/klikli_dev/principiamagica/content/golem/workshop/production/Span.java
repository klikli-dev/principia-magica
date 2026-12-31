// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * A run of finished crafts of one step of a production. Crafts are numbered from zero in the order of the step's crafts, see {@link Work}: the crafts
 * of a span are finished, their results are in the archives or delivered.
 *
 * @param step  the index of the step in the plan
 * @param start the number of the first finished craft of the span
 * @param count how many crafts of the span are finished, at least one
 */
public record Span(int step, int start, int count) {

    public static final Codec<Span> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(0, ProductionLimits.MAX_STEPS - 1).fieldOf("step").forGetter(Span::step),
            Codec.intRange(0, ProductionLimits.MAX_CRAFTS).fieldOf("start").forGetter(Span::start),
            Codec.intRange(1, ProductionLimits.MAX_CRAFTS).fieldOf("count").forGetter(Span::count)
    ).apply(instance, Span::new));

    /**
     * @return the number of the craft after the span
     */
    public int end() {
        return this.start + this.count;
    }
}
