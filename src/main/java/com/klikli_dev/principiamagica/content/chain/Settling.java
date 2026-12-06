// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import com.klikli_dev.principiamagica.content.principle.Principles;

import java.util.ArrayList;
import java.util.List;

/**
 * Settling: how libations join, see the design notes.
 * <p>
 * The addition arrives at the end of the base. At the contact point (last link of the base against first link of the addition):
 * <ul>
 *     <li>same principle: the multiplicities are stacked, the rest of the addition is appended, done;</li>
 *     <li>otherwise, including opposed principles: the rest of the addition is appended, done.</li>
 * </ul>
 * Opposed principles do not annul. They sit side by side and keep their Ka, the same as any two principles that do not stack. Union
 * refuses opposed pairs (see {@link Principles#union}), so they stay inert at this tier.
 * <p>
 * Later tiers are expected to reconcile opposed principles into exalted principles. That is not implemented, and nothing here
 * should assume it.
 * <p>
 * No Ka is lost by joining. Only the operations of a vessel dissipate Ka, see {@link Operations}. An offering whose chain is not
 * settled (e.g. rotten flesh, {@code Sap · Ash}) keeps its chain as it is.
 * <p>
 * The Ka of the result is the sum of both Ka, the volume is {@code Ka / W}. An addition identical to the base is merged as a whole.
 */
public final class Settling {

    /**
     * A successful settling.
     *
     * @param libation the resulting libation.
     */
    public record Settled(Libation libation) {
    }

    private Settling() {
    }

    /**
     * Offers a libation to a base libation, the offering may be unsettled, which is settled on its own first. The result is checked
     * against the vessel limits.
     *
     * @param base     the libation already in the vessel, may be empty.
     * @param offering the libation to dissolve in.
     * @param limits   the limits of the vessel receiving the result.
     * @return the settled libation, or {@link Outcome.Blocked} with the limit that the result would exceed.
     */
    public static Outcome<Settled> offer(Libation base, Libation offering, VesselLimits limits) {
        Libation self = selfSettle(offering);
        if (self.isEmpty()) {
            return checked(base, limits);
        }
        if (base.isEmpty()) {
            return checked(self, limits);
        }
        return checked(join(base, self, true), limits);
    }

    /**
     * Joins an addition to the end of a base, for the Sema Table. The links meet at the contact point and stack or append, see the
     * class documentation. Two identical chains do not merge as a whole: Silt joined to Silt is Silt², the Ka adds up with the stacked
     * multiplicity. An empty base takes the addition.
     *
     * @return the joined libation, or {@link Outcome.Blocked} with the limit that the result would exceed.
     */
    public static Outcome<Settled> combine(Libation base, Libation addition, VesselLimits limits) {
        return checked(join(base, addition, false), limits);
    }

    /**
     * Settles an unsettled libation on its own, by feeding its links one at a time, each with its share of the Ka. The last link takes
     * the rest, so no Ka is lost to rounding, except a share too small for one unit of its link.
     *
     * @return the settled libation. Not limit checked.
     */
    public static Libation selfSettle(Libation libation) {
        if (libation.isEmpty()) {
            return Libation.EMPTY;
        }
        List<Link> links = mergeAdjacent(libation.chain().links());
        int weight = libation.chain().weight();
        Libation current = Libation.EMPTY;
        int assigned = 0;
        for (int index = 0; index < links.size(); index++) {
            Link link = links.get(index);
            boolean last = index == links.size() - 1;
            int share = last ? libation.ka() - assigned : Libation.share(libation.ka(), link.weight(), weight);
            assigned += share;
            current = join(current, Libation.fromKa(Chain.of(link), share), false);
        }
        return current;
    }

    /**
     * Stacks adjacent links of the same principle, so that {@code Silt · Silt} and {@code Silt²} settle to the same chain.
     */
    static List<Link> mergeAdjacent(List<Link> links) {
        List<Link> merged = new ArrayList<>();
        for (Link link : links) {
            int lastIndex = merged.size() - 1;
            if (lastIndex >= 0 && Principles.isSame(merged.get(lastIndex).principle(), link.principle())) {
                Link last = merged.get(lastIndex);
                merged.set(lastIndex, new Link(last.principle(), last.multiplicity() + link.multiplicity()));
            } else {
                merged.add(link);
            }
        }
        return merged;
    }

    /**
     * Joins a piece to the end of a base, see the class documentation. Does not check limits and keeps the exact Ka. An empty side
     * takes the other.
     *
     * @param mergeIdentical true to merge an identical chain as a whole batch, the Ka adds up. False to stack the links instead, as
     *                       self settling feeds single links, which must stack with an identical link (Silt followed by Silt becomes Silt x2).
     */
    static Libation join(Libation base, Libation piece, boolean mergeIdentical) {
        if (base.isEmpty()) {
            return piece;
        }
        if (piece.isEmpty()) {
            return base;
        }
        int ka = base.ka() + piece.ka();
        if (mergeIdentical && base.chain().equals(piece.chain())) {
            return Libation.fromKa(base.chain(), ka);
        }

        List<Link> chain = new ArrayList<>(base.chain().links());
        List<Link> rest = new ArrayList<>(piece.chain().links());
        Link last = chain.getLast();
        Link first = rest.getFirst();
        if (Principles.isSame(last.principle(), first.principle())) {
            chain.set(chain.size() - 1, new Link(last.principle(), last.multiplicity() + first.multiplicity()));
            rest.removeFirst();
        }
        chain.addAll(rest);
        return Libation.fromKa(new Chain(chain), ka);
    }

    private static Outcome<Settled> checked(Libation libation, VesselLimits limits) {
        return limits.check(libation)
                .<Outcome<Settled>>map(Outcome.Blocked::new)
                .orElseGet(() -> new Outcome.Ok<>(new Settled(libation)));
    }
}
