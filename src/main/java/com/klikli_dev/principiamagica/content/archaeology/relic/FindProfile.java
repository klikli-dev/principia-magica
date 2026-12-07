// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic;

import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.decree.Decree;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Map;

/**
 * How a find is rolled: how likely a brushed block is a Principia find, how the payload types are weighted, and which principles the
 * location favours. A profile is the hook for location bias. A loot modifier carries its profile inline in its JSON, see
 * {@link RelicFindModifier}, so a datapack can tune the profile of each archaeology table without code.
 * <p>
 * The focus biases the candidate chains of the ostraca: a chain whose principles are in the focus weighs up to {@code 1 + focusBoost}
 * times as much, by the share of its principles that are in the focus. A chain with no focus principle keeps its weight.
 *
 * @param chance      the chance that a brushed block yields an encrusted relic, if the player started the mod and a payload is possible.
 * @param typeWeights a multiplier per payload type id, applied to the weight of the type. Types not listed have multiplier 1.
 * @param focus       the ids of the principles the location favours, such as {@code principiamagica:silt}.
 * @param focusBoost  how much a chain made only of focus principles outweighs a chain with none. Zero turns the focus off.
 */
public record FindProfile(double chance, Map<Identifier, Double> typeWeights, List<Identifier> focus, double focusBoost) {

    /**
     * The chance of a Principia find on a brushed block, in the default profile.
     */
    public static final double DEFAULT_CHANCE = 0.3;

    public static final FindProfile DEFAULT = new FindProfile(DEFAULT_CHANCE, Map.of(), List.of(), 0.0);

    public static final Codec<FindProfile> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.doubleRange(0.0, 1.0).optionalFieldOf("chance", DEFAULT_CHANCE).forGetter(FindProfile::chance),
            Codec.unboundedMap(Identifier.CODEC, Codec.DOUBLE).optionalFieldOf("type_weights", Map.of()).forGetter(FindProfile::typeWeights),
            Identifier.CODEC.listOf().optionalFieldOf("focus", List.of()).forGetter(FindProfile::focus),
            Codec.DOUBLE.optionalFieldOf("focus_boost", 0.0).forGetter(FindProfile::focusBoost)
    ).apply(instance, FindProfile::new));

    /**
     * A profile with no focus, for the tables that only bias the chance and the type weights.
     */
    public FindProfile(double chance, Map<Identifier, Double> typeWeights) {
        this(chance, typeWeights, List.of(), 0.0);
    }

    public FindProfile {
        typeWeights = Map.copyOf(typeWeights);
        focus = List.copyOf(focus);
        focusBoost = Math.max(0.0, focusBoost);
    }

    /**
     * @return the multiplier of the payload type with the id.
     */
    public double weightOf(Identifier type) {
        return this.typeWeights.getOrDefault(type, 1.0);
    }

    /**
     * @return the multiplier of a chain's weight from the focus: 1 if the chain has no focus principle, up to {@code 1 + focusBoost} if all
     * of its principles are in the focus. The principles are the expanded chain, see {@link Decree#expand}.
     */
    public double focusScale(List<Holder<Principle>> principles) {
        if (this.focus.isEmpty() || this.focusBoost <= 0.0 || principles.isEmpty()) {
            return 1.0;
        }
        long hits = principles.stream()
                .filter(principle -> principle.unwrapKey().map(key -> this.focus.contains(key.identifier())).orElse(false))
                .count();
        return 1.0 + this.focusBoost * hits / principles.size();
    }
}
