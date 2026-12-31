// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * A golem's work on the crafts of one step of a production, at one work mat. The golem makes the crafts numbered from {@code start}: the first
 * {@code made} are made already, the next {@code crafts} are still to make. Their inputs are in its pouch from the archives and storage, and the
 * results of the made crafts are the {@code outputs}, in the pouch too, until the golem puts them in the archives or delivers them. The {@code raws}
 * are the items of the pouch that were fetched from storage as raw materials for this work, so raw and produced items of the same kind stay
 * distinguishable. When the golem has nothing left in its pouch, the crafts are finished, see {@link Span}.
 * <p>
 * A work with no inputs yet is a claim: the golem has the crafts, and nothing else. The range of crafts, made and to make, is held by the work, so
 * no other golem makes it.
 *
 * @param golem   the golem that does the work
 * @param mat     the work mat the golem crafts at, held for the whole work
 * @param step    the index of the step in the plan
 * @param start   the number of the first craft of the work
 * @param made    how many crafts of the work are made, and not yet finished
 * @param crafts  how many crafts of the work are still to make
 * @param outputs what the made crafts left in the pouch, per exact item
 * @param raws    what the work fetched from storage as raw items and still holds in the pouch, per exact item
 */
public record Work(UUID golem, BlockPos mat, int step, int start, int made, int crafts, List<Amount> outputs, List<Amount> raws) {

    public static final Codec<Work> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("golem").forGetter(Work::golem),
            BlockPos.CODEC.fieldOf("mat").forGetter(Work::mat),
            Codec.intRange(0, ProductionLimits.MAX_STEPS - 1).fieldOf("step").forGetter(Work::step),
            Codec.intRange(0, ProductionLimits.MAX_CRAFTS).fieldOf("start").forGetter(Work::start),
            Codec.intRange(0, ProductionLimits.MAX_CRAFTS).fieldOf("made").forGetter(Work::made),
            Codec.intRange(0, ProductionLimits.MAX_CRAFTS).fieldOf("crafts").forGetter(Work::crafts),
            ProductionCodecs.bounded(Amount.CODEC, ProductionLimits.MAX_KINDS).fieldOf("outputs").forGetter(Work::outputs),
            ProductionCodecs.bounded(Amount.CODEC, ProductionLimits.MAX_KINDS).fieldOf("raws").forGetter(Work::raws)
    ).apply(instance, Work::new));

    public Work {
        outputs = List.copyOf(outputs == null ? List.of() : outputs);
        raws = List.copyOf(raws == null ? List.of() : raws);
    }

    /**
     * @return the number of the craft after the made ones: the first craft still to make
     */
    public int next() {
        return this.start + this.made;
    }

    /**
     * @return the number of the craft after the last one of the work
     */
    public int end() {
        return this.start + this.made + this.crafts;
    }

    /**
     * @return what is wrong with the work, or empty if it keeps its rules: outputs and raws of one or more items. A work whose raws were just
     * returned to storage is empty for the moment before it is finished.
     */
    public Optional<String> problem() {
        for (Amount output : this.outputs) {
            if (output.count() < 1) {
                return Optional.of("a work holds no outputs of a kind");
            }
        }
        for (Amount raw : this.raws) {
            if (raw.count() < 1) {
                return Optional.of("a work holds no raws of a kind");
            }
        }
        return Optional.empty();
    }

    /**
     * @return the work with the crafts made and the outputs changed
     */
    public Work withProgress(int newMade, int newCrafts, List<Amount> newOutputs) {
        return new Work(this.golem, this.mat, this.step, this.start, newMade, newCrafts, newOutputs, this.raws);
    }

    /**
     * @return the work with its outputs replaced
     */
    public Work withOutputs(List<Amount> newOutputs) {
        return new Work(this.golem, this.mat, this.step, this.start, this.made, this.crafts, newOutputs, this.raws);
    }

    /**
     * @return the work with its raw account replaced
     */
    public Work withRaws(List<Amount> newRaws) {
        return new Work(this.golem, this.mat, this.step, this.start, this.made, this.crafts, this.outputs, newRaws);
    }
}
