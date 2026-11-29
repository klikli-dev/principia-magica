// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The state of a vessel's pass that is kept when the vessel is broken, next to its libation (see
 * {@code DataComponentRegistry.STORED_LIBATION}): whether the pass ran on the contents, and the byproduct of a Natron Bed.
 * <p>
 * A vessel that is processed and placed again stays processed, so the pass does not run twice on the same contents.
 *
 * @param processed whether the pass ran on the contents and the vessel waits for them to empty.
 * @param byproduct the byproduct tank of a Natron Bed, empty for other vessels.
 */
public record VesselPass(boolean processed, Libation byproduct) {

    public static final Codec<VesselPass> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("processed", false).forGetter(VesselPass::processed),
            Libation.CODEC.optionalFieldOf("byproduct", Libation.EMPTY).forGetter(VesselPass::byproduct)
    ).apply(instance, VesselPass::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, VesselPass> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, VesselPass::processed,
            Libation.STREAM_CODEC, VesselPass::byproduct,
            VesselPass::new
    );

    public VesselPass {
        if (byproduct == null) {
            byproduct = Libation.EMPTY;
        }
    }
}
