// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.seshta;

import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.principle.Principles;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Picks the gap positions of a seshta for a player. Deterministic for a seed, so a papyrus keeps its gaps.
 */
public final class SeshtaGaps {

    /**
     * How much more likely a linking position is to be a gap than any other eligible position.
     */
    public static final int LINKING_WEIGHT = 4;

    private SeshtaGaps() {
    }

    /**
     * The seed of a papyrus: the player UUID hash xor the seshta id hash, so every player gets their own gaps.
     */
    public static long seedFor(UUID player, Identifier seshta) {
        return ((long) player.hashCode() << 32) ^ (seshta.hashCode() & 0xFFFFFFFFL);
    }

    /**
     * Picks the gap positions of the seshta. Only eligible positions can be gaps, see {@link Seshta#isEligible}. Each pick is weighted toward
     * the linking positions, by {@link #LINKING_WEIGHT}, and a position is picked at most once. Fewer gaps than the seshta asks for are
     * picked if there are fewer eligible positions.
     *
     * @return the sorted gap positions in the expanded sequence.
     */
    public static List<Integer> positions(Seshta seshta, long seed) {
        List<Holder<Principle>> principles = seshta.principles();
        Set<Integer> linking = Set.copyOf(seshta.linking());

        List<Integer> remaining = new ArrayList<>();
        for (int index = 0; index < principles.size(); index++) {
            if (Seshta.isEligible(seshta.tier(), principles.get(index))) {
                remaining.add(index);
            }
        }

        RandomSource random = RandomSource.create(seed);
        int count = Math.min(seshta.gaps(), remaining.size());
        List<Integer> chosen = new ArrayList<>(count);
        for (int pick = 0; pick < count; pick++) {
            // Prefer a position whose answer differs from the gaps already picked, so that one reading cannot solve two gaps by
            // itself. Only when every remaining position shares an answer with a picked gap is the choice unrestricted.
            List<Integer> pool = new ArrayList<>();
            for (int index : remaining) {
                if (chosen.stream().noneMatch(other -> Principles.isSame(principles.get(other), principles.get(index)))) {
                    pool.add(index);
                }
            }
            if (pool.isEmpty()) {
                pool = remaining;
            }

            int total = 0;
            for (int index : pool) {
                total += weight(index, linking);
            }
            int roll = random.nextInt(total);
            int position = 0;
            while (true) {
                int weight = weight(pool.get(position), linking);
                if (roll < weight) {
                    break;
                }
                roll -= weight;
                position++;
            }
            int picked = pool.get(position);
            remaining.remove(Integer.valueOf(picked));
            chosen.add(picked);
        }
        chosen.sort(Integer::compare);
        return chosen;
    }

    private static int weight(int index, Set<Integer> linking) {
        return linking.contains(index) ? LINKING_WEIGHT : 1;
    }
}
