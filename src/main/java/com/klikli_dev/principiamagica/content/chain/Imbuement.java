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
 * The imbuing an item received at the Imbuing Trough: the modifiers (the links of the libation after the core).
 * <p>
 * Stored as the {@code principiamagica:imbuement} data component of the result. Read it with {@code stack.get(IMBUEMENT)}, a stack
 * without the component has no imbuement (no modifiers, see {@link #of}).
 *
 * @param modifiers the links after the core of the libation the item was imbued with, in order. Never null, copied on construction.
 */
public record Imbuement(List<Link> modifiers) {

    public static final Codec<Imbuement> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Link.CODEC.listOf().optionalFieldOf("modifiers", List.of()).forGetter(Imbuement::modifiers)
    ).apply(instance, Imbuement::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Imbuement> STREAM_CODEC = StreamCodec.composite(
            Link.STREAM_CODEC.apply(ByteBufCodecs.list()), Imbuement::modifiers,
            Imbuement::new
    );

    public Imbuement {
        modifiers = List.copyOf(modifiers);
    }

    /**
     * @param imbuement the imbuement of a stack, or null if it has none.
     * @return the imbuement the stack counts with: the given one, or one without modifiers.
     */
    public static Imbuement of(Imbuement imbuement) {
        return imbuement == null ? new Imbuement(List.of()) : imbuement;
    }

    /**
     * @return the lines of the tooltip: the modifiers with their chain text when there are any.
     */
    public List<Component> tooltip() {
        List<Component> lines = new ArrayList<>();
        if (!this.modifiers.isEmpty()) {
            lines.add(Component.translatable("tooltip.principiamagica.imbuement.modifiers", Chain.of(this.modifiers).text()).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }
}
