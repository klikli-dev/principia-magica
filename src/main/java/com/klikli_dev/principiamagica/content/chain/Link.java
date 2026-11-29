// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * One element of a {@link Chain}: a principle repeated {@code multiplicity} times.
 * <p>
 * Datapack form: either an object {@code {"principle": "principiamagica:silt", "multiplicity": 2}} (multiplicity optional,
 * default 1) or the plain string {@code "principiamagica:silt"} for a single unit.
 *
 * @param principle    the principle of this link.
 * @param multiplicity how many units of the principle, at least 1.
 */
public record Link(Holder<Principle> principle, int multiplicity) {

    private static final Codec<Holder<Principle>> PRINCIPLE_CODEC = PrincipiaMagicaRegistries.PRINCIPLE.holderByNameCodec();

    private static final Codec<Link> OBJECT_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            PRINCIPLE_CODEC.fieldOf("principle").forGetter(Link::principle),
            Codec.intRange(1, Integer.MAX_VALUE).optionalFieldOf("multiplicity", 1).forGetter(Link::multiplicity)
    ).apply(instance, Link::new));

    private static final Codec<Link> STRING_CODEC = PRINCIPLE_CODEC.xmap(principle -> new Link(principle, 1), Link::principle);

    /**
     * Reads either the object or the string form, always writes the object form.
     */
    public static final Codec<Link> CODEC = Codec.either(STRING_CODEC, OBJECT_CODEC).xmap(
            either -> either.map(link -> link, link -> link),
            Either::right
    );

    public static final StreamCodec<RegistryFriendlyByteBuf, Link> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.holderRegistry(PrincipiaMagicaRegistries.Keys.PRINCIPLE), Link::principle,
            ByteBufCodecs.VAR_INT, Link::multiplicity,
            Link::new
    );

    public Link {
        if (multiplicity < 1) {
            throw new IllegalArgumentException("Link multiplicity must be at least 1, got " + multiplicity);
        }
    }

    /**
     * @return the weight of this link: multiplicity times the weight of its principle.
     */
    public int weight() {
        return this.multiplicity * this.principle.value().weight();
    }
}
