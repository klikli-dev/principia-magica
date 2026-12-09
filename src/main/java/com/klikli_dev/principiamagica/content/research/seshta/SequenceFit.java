// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.seshta;

import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.principle.Principles;
import net.minecraft.core.Holder;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Tests a chain against a seshta sequence. The system checks every offset, the player does not aim.
 * <p>
 * A placement fits if every principle of the chain equals the seshta principle at that position. Known positions and gaps are compared
 * against the same truth, so every fit is correct. A placement must lie fully inside the seshta and cover at least one unfilled gap.
 */
public final class SequenceFit {

    private SequenceFit() {
    }

    /**
     * A fitting placement.
     *
     * @param offset the position of the first principle of the chain in the seshta.
     * @param fills  the unfilled gap positions the placement covers. These are filled by it.
     */
    public record Fit(int offset, Set<Integer> fills) {
    }

    /**
     * @return every fitting placement of the chain, in offset order. Empty if none fits.
     */
    public static List<Fit> fits(List<Holder<Principle>> chain, List<Holder<Principle>> sequence, Set<Integer> unfilledGaps) {
        List<Fit> fits = new ArrayList<>();
        int length = chain.size();
        if (length == 0 || length > sequence.size()) {
            return fits;
        }
        for (int offset = 0; offset <= sequence.size() - length; offset++) {
            if (!matches(chain, sequence, offset)) {
                continue;
            }
            Set<Integer> fills = new TreeSet<>();
            for (int index = 0; index < length; index++) {
                if (unfilledGaps.contains(offset + index)) {
                    fills.add(offset + index);
                }
            }
            if (!fills.isEmpty()) {
                fits.add(new Fit(offset, fills));
            }
        }
        return fits;
    }

    /**
     * The gaps of each placement, in the placements' order, each sorted. This is what a desk shows of the placements of a reading.
     */
    public static List<List<Integer>> placementsOf(List<Fit> fits) {
        List<List<Integer>> placements = new ArrayList<>(fits.size());
        for (Fit fit : fits) {
            placements.add(List.copyOf(fit.fills()));
        }
        return placements;
    }

    /**
     * Chooses the one placement a click fills, so a reading fills one place and never all of them. Only the placement that covers the
     * preferred gap, the selected gap, may be chosen: with no preferred gap, or a gap no placement covers, nothing is chosen. The server
     * and the desk screen both call this, so the highlight shows the placement the click fills.
     *
     * @param placements   the gaps of each placement, see {@link #placementsOf}.
     * @param preferredGap the gap the player selected, or -1 for none.
     * @return the index of the chosen placement, -1 if no placement covers the preferred gap.
     */
    public static int choose(List<List<Integer>> placements, int preferredGap) {
        for (int index = 0; index < placements.size(); index++) {
            if (placements.get(index).contains(preferredGap)) {
                return index;
            }
        }
        return -1;
    }

    /**
     * @return the unfilled gap positions that the fitting placements of the chain fill. Empty if the chain does not fit.
     */
    public static Set<Integer> fillable(List<Holder<Principle>> chain, List<Holder<Principle>> sequence, Set<Integer> unfilledGaps) {
        Set<Integer> fillable = new TreeSet<>();
        for (Fit fit : fits(chain, sequence, unfilledGaps)) {
            fillable.addAll(fit.fills());
        }
        return fillable;
    }

    private static boolean matches(List<Holder<Principle>> chain, List<Holder<Principle>> sequence, int offset) {
        for (int index = 0; index < chain.size(); index++) {
            if (!Principles.isSame(chain.get(index), sequence.get(offset + index))) {
                return false;
            }
        }
        return true;
    }
}
