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
 * The imbuing an item received at the Imbuing Trough: its potency and the modifiers (the links of the libation after the core).
 * <p>
 * Stored as the {@code principiamagica:imbuement} data component of the result. Read it with {@code stack.get(IMBUEMENT)}, a stack
 * without the component has no imbuement (potency one, no modifiers, see {@link #of}).
 *
 * @param potency   the potency, at least one.
 * @param modifiers the links after the core of the libation the item was imbued with, in order. Never null, copied on construction.
 */
public record Imbuement(int potency, List<Link> modifiers) {

    /**
     * The potency of an item without the component, see {@link #of}.
     */
    public static final int DEFAULT_POTENCY = 1;

    public static final Codec<Imbuement> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.intRange(1, Integer.MAX_VALUE).fieldOf("potency").forGetter(Imbuement::potency),
            Link.CODEC.listOf().optionalFieldOf("modifiers", List.of()).forGetter(Imbuement::modifiers)
    ).apply(instance, Imbuement::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, Imbuement> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, Imbuement::potency,
            Link.STREAM_CODEC.apply(ByteBufCodecs.list()), Imbuement::modifiers,
            Imbuement::new
    );

    public Imbuement {
        if (potency < 1) {
            throw new IllegalArgumentException("Imbuement potency must be at least 1, got " + potency);
        }
        modifiers = List.copyOf(modifiers);
    }

    /**
     * @param imbuement the imbuement of a stack, or null if it has none.
     * @return the imbuement the stack counts with: the given one, or potency one without modifiers.
     */
    public static Imbuement of(Imbuement imbuement) {
        return imbuement == null ? new Imbuement(DEFAULT_POTENCY, List.of()) : imbuement;
    }

    /**
     * @return the potency as a Roman numeral, e.g. {@code II}. Potencies above three are written in decimal.
     */
    public static String roman(int potency) {
        return switch (potency) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> Integer.toString(potency);
        };
    }

    /**
     * @return the lines of the tooltip: the potency, and the modifiers with their chain text when there are any.
     */
    public List<Component> tooltip() {
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("tooltip.principiamagica.imbuement.potency", roman(this.potency)).withStyle(ChatFormatting.GOLD));
        if (!this.modifiers.isEmpty()) {
            lines.add(Component.translatable("tooltip.principiamagica.imbuement.modifiers", Chain.of(this.modifiers).text()).withStyle(ChatFormatting.GRAY));
        }
        return lines;
    }
}
