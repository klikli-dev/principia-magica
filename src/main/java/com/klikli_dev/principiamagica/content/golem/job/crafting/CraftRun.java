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
 * One run of a crafting golem: a batch of crafts of the tablet's recipe, for a purpose. The stages are gather, craft and deliver, in that order.
 * <p>
 * The run's claim on the stock is the results it still owes: the results of the crafts left plus the results held in the pouch, see
 * {@link #remaining}. Other golems of a shared storage count the claim as stock, so they do not craft the same items again.
 *
 * @param stage   the stage the run is in
 * @param purpose what the crafted items are for, see {@link CraftPurpose}
 * @param result  the item one craft makes, with the count of one craft
 * @param crafts  how many crafts are left in the batch
 */
public record CraftRun(CraftStage stage, CraftPurpose purpose, ItemStack result, int crafts) {

    /**
     * The most crafts a saved run can have left. A batch is at most {@link CraftPlanning#BATCH_MAX}, the bound only guards decoding.
     */
    public static final int MAX_CRAFTS = 64;

    public static final Codec<CraftRun> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            CraftStage.CODEC.fieldOf("stage").forGetter(CraftRun::stage),
            CraftPurpose.CODEC.fieldOf("purpose").forGetter(CraftRun::purpose),
            ItemStack.CODEC.validate(stack -> stack.isEmpty()
                            ? DataResult.error(() -> "A craft run needs a result")
                            : DataResult.success(stack))
                    .fieldOf("result").forGetter(CraftRun::result),
            Codec.intRange(0, MAX_CRAFTS).fieldOf("crafts").forGetter(CraftRun::crafts)
    ).apply(instance, CraftRun::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CraftRun> STREAM_CODEC = StreamCodec.composite(
            CraftStage.STREAM_CODEC, CraftRun::stage,
            CraftPurpose.STREAM_CODEC, CraftRun::purpose,
            ItemStack.OPTIONAL_STREAM_CODEC, CraftRun::result,
            ByteBufCodecs.VAR_INT, CraftRun::crafts,
            CraftRun::new
    );

    public CraftRun {
        result = result.copyWithCount(Math.max(1, result.getCount()));
        crafts = Math.max(0, Math.min(MAX_CRAFTS, crafts));
    }

    /**
     * The result compares by {@link ItemStack#matches}, see {@link TabletRecipe#equals}: a record of stacks compares by identity otherwise.
     */
    @Override
    public boolean equals(Object other) {
        return other instanceof CraftRun that
                && this.stage == that.stage
                && this.purpose.equals(that.purpose)
                && ItemStack.matches(this.result, that.result)
                && this.crafts == that.crafts;
    }

    @Override
    public int hashCode() {
        return Objects.hash(this.stage, this.purpose, this.result.getItem(), this.crafts);
    }

    /**
     * @return the run in another stage
     */
    public CraftRun withStage(CraftStage newStage) {
        return new CraftRun(newStage, this.purpose, this.result, this.crafts);
    }

    /**
     * @return the run with another number of crafts left
     */
    public CraftRun withCrafts(int newCrafts) {
        return new CraftRun(this.stage, this.purpose, this.result, newCrafts);
    }

    /**
     * @return the results the run still owes: the results of the crafts left, plus the results of this kind held in the pouch
     */
    public int remaining(CraftPouch pouch) {
        return this.crafts * this.result.getCount() + pouch.count(stack -> ItemStack.isSameItemSameComponents(stack, this.result));
    }

    /**
     * @return the claim the run makes on the stock of its purpose, see {@link CraftClaim}
     */
    public CraftClaim claim(CraftPouch pouch) {
        return new CraftClaim(this.purpose.container(), this.result, this.remaining(pouch));
    }
}
