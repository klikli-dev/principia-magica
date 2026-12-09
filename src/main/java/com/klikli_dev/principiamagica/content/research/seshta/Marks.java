// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.seshta;

import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.principle.Principles;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Marks tell how close a probe principle is to a hidden gap principle, without revealing the gap principle.
 * <p>
 * The rules are ordered from strongest to weakest: {@link Mark#EXACT}, {@link Mark#TWIN}, {@link Mark#KIN}, {@link Mark#NONE}.
 */
public final class Marks {

    private Marks() {
    }

    /**
     * The mark of a probe principle against a gap principle.
     * <ul>
     *     <li>exact: the same principle.</li>
     *     <li>twin: two compounds with the same primals, the light and dark pair, e.g. Loam and Mire.</li>
     *     <li>kin: the principles share at least one primal.</li>
     *     <li>none: otherwise.</li>
     * </ul>
     */
    public static Mark of(Holder<Principle> probe, Holder<Principle> gap) {
        if (Principles.isSame(probe, gap)) {
            return Mark.EXACT;
        }
        Set<Identifier> probePrimals = primals(probe);
        Set<Identifier> gapPrimals = primals(gap);
        if (isCompound(probe) && isCompound(gap) && probePrimals.equals(gapPrimals)) {
            return Mark.TWIN;
        }
        for (Identifier primal : probePrimals) {
            if (gapPrimals.contains(primal)) {
                return Mark.KIN;
            }
        }
        return Mark.NONE;
    }

    /**
     * The strongest mark over a set of probe principles, e.g. over the principles of an item's reading.
     *
     * @return the strongest mark, {@link Mark#NONE} if there are no probes.
     */
    public static Mark best(Collection<Holder<Principle>> probes, Holder<Principle> gap) {
        Mark best = Mark.NONE;
        for (Holder<Principle> probe : probes) {
            Mark mark = of(probe, gap);
            if (mark.isStrongerThan(best)) {
                best = mark;
            }
        }
        return best;
    }

    /**
     * @return the identifiers of the primal principles a principle is made of. A primal is made of itself.
     */
    public static Set<Identifier> primals(Holder<Principle> principle) {
        Set<Identifier> primals = new LinkedHashSet<>();
        collectPrimals(principle, primals);
        return primals;
    }

    private static void collectPrimals(Holder<Principle> principle, Set<Identifier> into) {
        Principle value = principle.value();
        if (value.isPrimal()) {
            principle.unwrapKey().ifPresent(key -> into.add(key.identifier()));
            return;
        }
        for (Holder<Principle> component : value.components()) {
            collectPrimals(component, into);
        }
    }

    private static boolean isCompound(Holder<Principle> principle) {
        return principle.value().grade() == Principle.Grade.COMPOUND;
    }
}
