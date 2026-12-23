// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.Objects;

/**
 * One run of a crafting golem: a batch of crafts of a tablet's recipe, for a purpose. The stages are gather, craft and deliver, in that order.
 * <p>
 * The run carries its own copy of the tablet it crafts from. The copy is taken when the run starts, from the golem's own tablet or from a shelf of
 * its workshop, so the run does not depend on the tablet staying where it was: a tablet taken off a shelf mid-run does not end it, while the
 * golem's own tablet taken or swapped does, see {@link com.klikli_dev.principiamagica.content.golem.entity.GolemEntity}.
 * <p>
 * The run's claim on the stock is the results it still owes: the results of the crafts left plus the results held in the pouch, see
 * {@link #remaining}. Other golems of a shared storage count the claim as stock, so they do not craft the same items again.
 * <p>
 * Saved runs of PRINCIPIA-4 hold the result alone. They load with the result as the tablet's result and a blank pattern; the golem fixes the
 * pattern up from its own tablet when it loads, see {@link com.klikli_dev.principiamagica.content.golem.entity.GolemEntity}.
 *
 * @param stage   the stage the run is in
 * @param purpose what the crafted items are for, see {@link CraftPurpose}
 * @param tablet  the tablet the run crafts from: its pattern, its recipe and the result of one craft
 * @param crafts  how many crafts are left in the batch
 */
public record CraftRun(CraftStage stage, CraftPurpose purpose, TabletRecipe tablet, int crafts) {

    /**
     * The most crafts a saved run can have left. A batch is at most {@link CraftPlanning#BATCH_MAX}, the bound only guards decoding.
     */
    public static final int MAX_CRAFTS = 64;

    private static final Codec<CraftRun> CURRENT = RecordCodecBuilder.create(instance -> instance.group(
            CraftStage.CODEC.fieldOf("stage").forGetter(CraftRun::stage),
            CraftPurpose.CODEC.fieldOf("purpose").forGetter(CraftRun::purpose),
            TabletRecipe.CODEC.validate(tablet -> tablet.result().isEmpty()
                            ? DataResult.error(() -> "A craft run needs a tablet with a result")
                            : DataResult.success(tablet))
                    .fieldOf("tablet").forGetter(CraftRun::tablet),
            Codec.intRange(0, MAX_CRAFTS).fieldOf("crafts").forGetter(CraftRun::crafts)
    ).apply(instance, CraftRun::new));

    /**
     * The PRINCIPIA-4 form, read only: the result of one craft, and no tablet.
     */
    private record Legacy(CraftStage stage, CraftPurpose purpose, ItemStack result, int crafts) {

        private static final Codec<Legacy> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                CraftStage.CODEC.fieldOf("stage").forGetter(Legacy::stage),
                CraftPurpose.CODEC.fieldOf("purpose").forGetter(Legacy::purpose),
                ItemStack.CODEC.validate(stack -> stack.isEmpty()
                                ? DataResult.error(() -> "A craft run needs a result")
                                : DataResult.success(stack))
                        .fieldOf("result").forGetter(Legacy::result),
                Codec.intRange(0, MAX_CRAFTS).fieldOf("crafts").forGetter(Legacy::crafts)
        ).apply(instance, Legacy::new));
    }

    /**
     * Writes the tablet form. Reads the tablet form, or the PRINCIPIA-4 form with the result alone.
     */
    public static final Codec<CraftRun> CODEC = CURRENT.withAlternative(Legacy.CODEC.xmap(
            legacy -> new CraftRun(legacy.stage(), legacy.purpose(), TabletRecipe.withResult(legacy.result()), legacy.crafts()),
            run -> new Legacy(run.stage(), run.purpose(), run.result(), run.crafts())));

    public static final StreamCodec<RegistryFriendlyByteBuf, CraftRun> STREAM_CODEC = StreamCodec.composite(
            CraftStage.STREAM_CODEC, CraftRun::stage,
            CraftPurpose.STREAM_CODEC, CraftRun::purpose,
            TabletRecipe.STREAM_CODEC, CraftRun::tablet,
            ByteBufCodecs.VAR_INT, CraftRun::crafts,
            CraftRun::new
    );

    public CraftRun {
        crafts = Math.max(0, Math.min(MAX_CRAFTS, crafts));
    }

    /**
     * @return the result of one craft: the tablet's result, a stack of at least one
     */
    public ItemStack result() {
        return this.tablet.result().copyWithCount(Math.max(1, this.tablet.result().getCount()));
    }

    /**
     * The tablet compares by its value, see {@link TabletRecipe#equals}: a record of stacks compares by identity otherwise.
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof CraftRun that
                && this.stage == that.stage
                && this.purpose.equals(that.purpose)
                && this.tablet.equals(that.tablet)
                && this.crafts == that.crafts;
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.stage, this.purpose, this.tablet, this.crafts);
    }

    /**
     * @return the run in another stage
     */
    public CraftRun withStage(CraftStage newStage) {
        return new CraftRun(newStage, this.purpose, this.tablet, this.crafts);
    }

    /**
     * @return the run with another number of crafts left
     */
    public CraftRun withCrafts(int newCrafts) {
        return new CraftRun(this.stage, this.purpose, this.tablet, newCrafts);
    }

    /**
     * @return the run crafting from another tablet, used to fix up a PRINCIPIA-4 run
     */
    public CraftRun withTablet(TabletRecipe newTablet) {
        return new CraftRun(this.stage, this.purpose, newTablet, this.crafts);
    }

    /**
     * @return the results the run still owes: the results of the crafts left, plus the results of this kind held in the pouch
     */
    public int remaining(CraftPouch pouch) {
        return this.crafts * this.result().getCount() + pouch.count(stack -> ItemStack.isSameItemSameComponents(stack, this.result()));
    }

    /**
     * @return the claim the run makes on the stock of its purpose, see {@link CraftClaim}
     */
    public CraftClaim claim(CraftPouch pouch) {
        return new CraftClaim(this.purpose.container(), this.result(), this.remaining(pouch));
    }
}
