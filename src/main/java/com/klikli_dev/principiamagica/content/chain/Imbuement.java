// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.ArrayList;
import java.util.List;

/**
 * The extra principles an imbued variant was made with: the links of its recipe chain after the base chain of its item.
 * A variant made by a longer chain carries exactly those links, a base variant carries no imbuement at all.
 * <p>
 * Stored as the {@code principiamagica:imbuement} data component of the result. Read it with {@code stack.get(IMBUEMENT)}, a stack
 * without the component has no extra principles (see {@link #of}).
 *
 * @param links the extra principles of the variant, in order. Never null, copied on construction.
 */
public record Imbuement(List<Link> links) {

    public static final Codec<Imbuement> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Link.CODEC.listOf().optionalFieldOf("links", List.of()).forGetter(Imbuement::links)
    ).apply(instance, Imbuement::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Imbuement> STREAM_CODEC = StreamCodec.composite(
            Link.STREAM_CODEC.apply(ByteBufCodecs.list()), Imbuement::links,
            Imbuement::new
    );

    public Imbuement {
        links = List.copyOf(links);
    }

    /**
     * @param imbuement the imbuement of a stack, or null if it has none.
     * @return the imbuement the stack counts with: the given one, or one without extra principles.
     */
    public static Imbuement of(Imbuement imbuement) {
        return imbuement == null ? new Imbuement(List.of()) : imbuement;
    }

    /**
     * @return the lines of the tooltip: the extra principles with their chain text when there are any.
     */
    public List<Component> tooltip() {
        List<Component> lines = new ArrayList<>();
        if (!this.links.isEmpty()) {
            lines.add(Component.translatable("tooltip.principiamagica.imbuement.extra_principles", Chain.of(this.links).text()).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }
}
