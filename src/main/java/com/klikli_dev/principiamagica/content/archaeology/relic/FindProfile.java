// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic;

import net.minecraft.resources.Identifier;

import java.util.Map;

/**
 * How a find is rolled: how likely a brushed block is a Principia find, and how the payload types are weighted. A profile is the hook for
 * location bias. A structure or biome pool names a profile in its loot modifier, see {@link RelicFindModifier}, and the profile changes the
 * chance and the type weights without touching the payload types.
 *
 * @param chance      the chance that a brushed block yields an encrusted relic, if the player started the mod and a payload is possible.
 * @param typeWeights a multiplier per payload type id, applied to the weight of the type. Types not listed have multiplier 1.
 */
public record FindProfile(double chance, Map<Identifier, Double> typeWeights) {

    /**
     * The chance of a Principia find on a brushed block, in the default profile.
     */
    public static final double DEFAULT_CHANCE = 0.3;

    public static final FindProfile DEFAULT = new FindProfile(DEFAULT_CHANCE, Map.of());

    public FindProfile {
        typeWeights = Map.copyOf(typeWeights);
    }

    /**
     * @return the multiplier of the payload type with the id.
     */
    public double weightOf(Identifier type) {
        return this.typeWeights.getOrDefault(type, 1.0);
    }
}
