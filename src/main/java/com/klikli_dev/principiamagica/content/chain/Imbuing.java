// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import java.util.List;
import java.util.Optional;

/**
 * Helpers for imbuing (Imbuing Trough): matching the core chain of a recipe against the chain in the trough, and computing the
 * potency an amount of Ka reaches.
 * <p>
 * Pure logic, no world dependencies.
 */
public final class Imbuing {

    /**
     * The highest potency at T1. Recipes may ask for more, the trough caps them at this.
     */
    public static final int T1_MAX_POTENCY = 3;

    private Imbuing() {
    }

    /**
     * A libation's chain matches a core if it starts with the core: the links of the core must equal the first links of the chain,
     * principles and multiplicities alike. The links after the core are the modifiers.
     * <p>
     * An empty core never matches.
     *
     * @return the modifiers (the links after the core), or empty if the chain does not start with the core.
     */
    public static Optional<List<Link>> startsWithCore(Chain chain, Chain core) {
        if (core.isEmpty() || core.length() > chain.length()) {
            return Optional.empty();
        }
        for (int index = 0; index < core.length(); index++) {
            if (!core.links().get(index).equals(chain.links().get(index))) {
                return Optional.empty();
            }
        }
        return Optional.of(chain.links().subList(core.length(), chain.length()));
    }

    /**
     * The potency an amount of Ka reaches: {@code min(maxPotency, floor(ka / kaPerLevel))}, zero if the Ka is not enough for one level.
     *
     * @param ka         the Ka available in the trough.
     * @param kaPerLevel the Ka that one potency level costs.
     * @param maxPotency the maximum potency, the T1 cap is 3.
     */
    public static int potency(int ka, int kaPerLevel, int maxPotency) {
        if (kaPerLevel <= 0 || ka <= 0) {
            return 0;
        }
        return Math.min(maxPotency, ka / kaPerLevel);
    }
}
