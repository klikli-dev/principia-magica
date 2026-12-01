// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.vessel;

import com.klikli_dev.principiamagica.content.chain.Technique;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Optional;

/**
 * The state of a vessel that is kept when the vessel is broken, next to its libation (see
 * {@code DataComponentRegistry.STORED_LIBATION}): whether the pass ran on the contents, its technique and its filter.
 * <p>
 * A vessel that is processed and placed again stays processed, so the pass does not run twice on the same contents.
 *
 * @param processed whether the pass ran on the contents and the vessel waits for them to empty.
 * @param technique the technique the vessel runs.
 * @param filter    the filter principle of the Directed technique, if set.
 */
public record VesselPass(boolean processed, Technique technique, Optional<Holder<Principle>> filter) {

    private static final Codec<Holder<Principle>> PRINCIPLE_CODEC = PrincipiaMagicaRegistries.PRINCIPLE.holderByNameCodec();
    private static final Codec<Technique> TECHNIQUE_CODEC = Codec.STRING.xmap(Technique::valueOf, Technique::name);
    private static final StreamCodec<ByteBuf, Technique> TECHNIQUE_STREAM_CODEC = ByteBufCodecs.VAR_INT
            .map(ordinal -> Technique.values()[ordinal], Technique::ordinal);

    public static final Codec<VesselPass> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.BOOL.optionalFieldOf("processed", false).forGetter(VesselPass::processed),
            TECHNIQUE_CODEC.optionalFieldOf("technique", Technique.STANDARD).forGetter(VesselPass::technique),
            PRINCIPLE_CODEC.optionalFieldOf("filter").forGetter(VesselPass::filter)
    ).apply(instance, VesselPass::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, VesselPass> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, VesselPass::processed,
            TECHNIQUE_STREAM_CODEC, VesselPass::technique,
            ByteBufCodecs.optional(ByteBufCodecs.holderRegistry(PrincipiaMagicaRegistries.Keys.PRINCIPLE)), VesselPass::filter,
            VesselPass::new
    );

    public VesselPass {
        if (technique == null) {
            technique = Technique.STANDARD;
        }
        if (filter == null) {
            filter = Optional.empty();
        }
    }

    /**
     * @return whether there is anything to keep: a processed vessel, or a technique or filter that is not the default.
     */
    public boolean isDefault() {
        return !this.processed && this.technique == Technique.STANDARD && this.filter.isEmpty();
    }
}
