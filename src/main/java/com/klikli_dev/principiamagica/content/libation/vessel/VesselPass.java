// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.chain.Technique;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The state of a vessel that is kept when the vessel is broken, next to its libation (see
 * {@code DataComponentRegistry.STORED_LIBATION}): whether the pass ran on the contents and its technique.
 * <p>
 * A vessel that is processed and placed again stays processed, so the pass does not run twice on the same contents.
 *
 * @param processed whether the pass ran on the contents and the vessel waits for them to empty.
 * @param technique the technique the vessel runs.
 */
public record VesselPass(boolean processed, Technique technique) {

    private static final StreamCodec<ByteBuf, Technique> TECHNIQUE_STREAM_CODEC = ByteBufCodecs.VAR_INT
            .map(ordinal -> ordinal < Technique.values().length ? Technique.values()[ordinal] : Technique.STANDARD, Technique::ordinal);

    /**
     * A stored technique that is no longer a technique reads as the standard one, see {@link Technique#parse}.
     */
    public static final Codec<VesselPass> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("processed", false).forGetter(VesselPass::processed),
            Codec.STRING.xmap(Technique::parse, Technique::name).optionalFieldOf("technique", Technique.STANDARD).forGetter(VesselPass::technique)
    ).apply(instance, VesselPass::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, VesselPass> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, VesselPass::processed,
            TECHNIQUE_STREAM_CODEC, VesselPass::technique,
            VesselPass::new
    );

    public VesselPass {
        if (technique == null) {
            technique = Technique.STANDARD;
        }
    }

    /**
     * @return whether there is anything to keep: a processed vessel, or a technique that is not the default.
     */
    public boolean isDefault() {
        return !this.processed && this.technique == Technique.STANDARD;
    }
}
