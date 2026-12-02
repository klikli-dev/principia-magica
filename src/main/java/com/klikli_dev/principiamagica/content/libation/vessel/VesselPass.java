// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The state of a vessel that is kept when the vessel is broken, next to its libation (see
 * {@code DataComponentRegistry.STORED_LIBATION}): whether the pass ran on the contents.
 * <p>
 * A vessel that is processed and placed again stays processed, so the pass does not run twice on the same contents.
 *
 * @param processed whether the pass ran on the contents and the vessel waits for them to empty.
 */
public record VesselPass(boolean processed) {

    public static final Codec<VesselPass> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("processed", false).forGetter(VesselPass::processed)
    ).apply(instance, VesselPass::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, VesselPass> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, VesselPass::processed,
            VesselPass::new
    );

    /**
     * @return whether there is anything to keep: a processed vessel.
     */
    public boolean isDefault() {
        return !this.processed;
    }
}
