// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;

/**
 * An ordered, immutable sequence of {@link Link}s, the principle structure of a {@link Libation}.
 * <p>
 * Text form: {@code Silt² · Ash}, superscript multiplicities (omitted for 1) separated by {@value #SEPARATOR}.
 * <p>
 * Datapack form: a list of {@link Link#CODEC} entries, e.g. {@code ["principiamagica:silt", {"principle": "principiamagica:ash", "multiplicity": 2}]}.
 *
 * @param links the links, from front to back. Never null, copied on construction.
 */
public record Chain(List<Link> links) {

    public static final String SEPARATOR = " · ";
    public static final int DEFAULT_COLOR = 0xFFFFFF;
    private static final String SUPERSCRIPT_DIGITS = "⁰¹²³⁴⁵⁶⁷⁸⁹";

    public static final Chain EMPTY = new Chain(List.of());

    public static final Codec<Chain> CODEC = Link.CODEC.listOf().xmap(Chain::of, Chain::links)
            .validate(Chain::validateWeight);

    public static final StreamCodec<RegistryFriendlyByteBuf, Chain> STREAM_CODEC = Link.STREAM_CODEC.apply(ByteBufCodecs.list())
            .map(Chain::of, Chain::links);

    public Chain {
        links = List.copyOf(links);
    }

    public static Chain of(Link... links) {
        return new Chain(List.of(links));
    }

    public static Chain of(List<Link> links) {
        return new Chain(links);
    }

    /**
     * Rejects datapack chains whose total weight does not fit the int weight, which would otherwise wrap and break the volume math.
     */
    private static DataResult<Chain> validateWeight(Chain chain) {
        long total = 0;
        for (Link link : chain.links()) {
            total += (long) link.multiplicity() * link.principle().value().weight();
        }
        if (total > Integer.MAX_VALUE) {
            long exceeded = total;
            return DataResult.error(() -> "Chain weight " + exceeded + " exceeds " + Integer.MAX_VALUE);
        }
        return DataResult.success(chain);
    }

    /**
     * @return the sum of the weights of all links, W in the Ka formula {@code Ka = volume × W}.
     */
    public int weight() {
        return weightOf(this.links);
    }

    /**
     * @return the sum of the weights of the links, see {@link #weight()}.
     */
    public static int weightOf(List<Link> links) {
        int weight = 0;
        for (Link link : links) {
            weight += link.weight();
        }
        return weight;
    }

    public int length() {
        return this.links.size();
    }

    public boolean isEmpty() {
        return this.links.isEmpty();
    }

    /**
     * The static colour of the chain, taken from its first link. Use this for stored or server-side colours.
     * For rendering, use the animated colour in the client-side {@code ChainColors} helper, which cycles through all links.
     *
     * @return the colour of the first link. {@link #DEFAULT_COLOR} for empty chains.
     */
    public int representativeColor() {
        return this.links.isEmpty() ? DEFAULT_COLOR : this.links.getFirst().principle().value().color();
    }

    /**
     * @return a new chain with the given links appended.
     */
    public Chain append(List<Link> more) {
        List<Link> combined = new ArrayList<>(this.links);
        combined.addAll(more);
        return new Chain(combined);
    }

    /**
     * @return the chain as coloured text, e.g. {@code Silt² · Ash}. Each principle is coloured with its own colour, the separators are grey.
     */
    public MutableComponent text() {
        MutableComponent text = Component.empty();
        for (int index = 0; index < this.links.size(); index++) {
            Link link = this.links.get(index);
            if (index > 0) {
                text.append(Component.literal(SEPARATOR).withStyle(ChatFormatting.GRAY));
            }
            text.append(link.principle().value().name());
            if (link.multiplicity() > 1) {
                text.append(Component.literal(superscript(link.multiplicity())).withColor(link.principle().value().color()));
            }
        }
        return text;
    }

    /**
     * @return the number as superscript digits, e.g. 2 becomes {@code ²}.
     */
    public static String superscript(int number) {
        StringBuilder builder = new StringBuilder();
        for (char digit : Integer.toString(number).toCharArray()) {
            builder.append(SUPERSCRIPT_DIGITS.charAt(digit - '0'));
        }
        return builder.toString();
    }
}
