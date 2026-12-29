// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The stages of a {@link CraftRun}. The ordinals are saved and synced: append only.
 */
public enum CraftStage {
    /**
     * The golem fetches the ingredients of the batch into its pouch.
     */
    GATHER,
    /**
     * The golem sits down and crafts one item after the other from the pouch.
     */
    CRAFT,
    /**
     * The golem brings the results to the container the run is for.
     */
    DELIVER;

    public static final Codec<CraftStage> CODEC = Codec.intRange(0, values().length - 1).xmap(index -> values()[index], CraftStage::ordinal);

    public static final StreamCodec<ByteBuf, CraftStage> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(index -> values()[index], CraftStage::ordinal);
}
