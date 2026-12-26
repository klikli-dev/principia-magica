// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;

/**
 * The crafts of a machine step that are in a machine: their inputs went in, and their results are not collected yet. The crafts are numbered as those of
 * a {@link Work}. What the machine does with them is the machine batch at the position, whose purpose names the same production, step and first craft;
 * this entry is what the production knows about it, so that a batch that is gone is noticed.
 *
 * @param machine the position of the machine
 * @param step    the index of the step in the plan
 * @param start   the number of the first craft in the machine
 * @param crafts  how many crafts are in the machine
 */
public record MachineRun(BlockPos machine, int step, int start, int crafts) {

    public static final Codec<MachineRun> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("machine").forGetter(MachineRun::machine),
            Codec.intRange(0, ProductionLimits.MAX_STEPS - 1).fieldOf("step").forGetter(MachineRun::step),
            Codec.intRange(0, ProductionLimits.MAX_CRAFTS).fieldOf("start").forGetter(MachineRun::start),
            Codec.intRange(1, ProductionLimits.MAX_CRAFTS).fieldOf("crafts").forGetter(MachineRun::crafts)
    ).apply(instance, MachineRun::new));

    /**
     * @return the number of the craft after the last one in the machine
     */
    public int end() {
        return this.start + this.crafts;
    }
}
