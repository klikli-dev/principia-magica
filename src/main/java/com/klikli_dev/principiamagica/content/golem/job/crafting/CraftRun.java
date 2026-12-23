// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

/**
 * One run of a golem: the item it crafts for a container, and how many of it the container still has to receive from this run.
 * <p>
 * The run is a claim on the container's stock. While a run is open, the items it still has to deliver count as stock for the container, so
 * another golem of the same shared storage does not craft the same items again. The claim is released when the run ends.
 *
 * @param target    the canonical position of the container the results go to
 * @param result    the item the run crafts, a stack of one
 * @param remaining how many items of the result the run still has to deliver to the target
 */
public record CraftRun(BlockPos target, ItemStack result, int remaining) {

    public static final Codec<CraftRun> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("target").forGetter(CraftRun::target),
            ItemStack.CODEC.fieldOf("result").forGetter(CraftRun::result),
            Codec.INT.fieldOf("remaining").forGetter(CraftRun::remaining)
    ).apply(instance, CraftRun::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, CraftRun> STREAM_CODEC = StreamCodec.composite(
            BlockPos.STREAM_CODEC, CraftRun::target,
            ItemStack.STREAM_CODEC, CraftRun::result,
            ByteBufCodecs.VAR_INT, CraftRun::remaining,
            CraftRun::new
    );

    public CraftRun {
        result = result.copyWithCount(1);
    }

    /**
     * @return the run with the given number of items still to deliver
     */
    public CraftRun withRemaining(int newRemaining) {
        return new CraftRun(this.target, this.result, Math.max(0, newRemaining));
    }

    /**
     * @return true if the run has nothing left to deliver, so it is finished and its claim ends
     */
    public boolean isFinished() {
        return this.remaining <= 0;
    }
}
