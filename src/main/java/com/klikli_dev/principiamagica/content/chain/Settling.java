// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import com.klikli_dev.principiamagica.content.principle.Principles;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Settling: how an offering joins a libation (dissolution in a Libation Slab), see the design notes.
 * <p>
 * The offering chain arrives at the end of the base chain. Then, at the contact point (last link of the base against first
 * link of the offering), repeatedly:
 * <ul>
 *     <li>same principle: the multiplicities are stacked, the rest of the offering is appended, done;</li>
 *     <li>opposed principles: k = min of both multiplicities is annulled on both sides. Each side loses its Ka share of the
 *     annulled link, {@code side Ka × (k × w) / side W}, rounded down (see {@link Libation#share}). Emptied links are
 *     removed and the next links meet;</li>
 *     <li>otherwise: the rest of the offering is appended, done.</li>
 * </ul>
 * An offering whose chain is identical to the base chain is merged: the Ka adds up.
 * <p>
 * The Ka of the result is {@code baseKa + offeringKa − annulled}, the volume is {@code Ka / W}. Offerings whose chains
 * are not settled (e.g. rotten flesh {@code Sap · Ash}) are settled on their own first, by feeding their links one at a time. Each
 * link takes its share of the offering Ka, {@code ka × (m × w) / W}, rounded down, and the last link takes the rest, so no Ka is lost
 * to rounding.
 */
public final class Settling {

    /**
     * A successful settling.
     *
     * @param libation   the resulting libation (empty if everything annulled).
     * @param annulledKa the Ka destroyed by annulment, including the annulment of the offering's own unsettled parts.
     */
    public record Settled(Libation libation, int annulledKa) {
    }

    /**
     * A joined chain with its exact Ka, the volume is derived from the Ka (which floors).
     *
     * @param chain    the joined chain.
     * @param ka       the exact Ka of the joined chain.
     * @param annulled the Ka destroyed by annulment while joining.
     */
    record Joined(Chain chain, int ka, int annulled) {
    }

    /**
     * The result of settling an offering on its own, see {@link #selfSettle}.
     */
    private record Run(Libation libation, int annulled) {
    }

    private Settling() {
    }

    /**
     * Offers a libation to a base libation, the offering may be unsettled. Opposed principles annul. The result is checked against the
     * vessel limits.
     *
     * @param base     the libation already in the vessel, may be empty.
     * @param offering the libation to dissolve in.
     * @param limits   the limits of the vessel receiving the result.
     * @return the settled libation, or {@link Outcome.Blocked} with the limit that the result would exceed.
     */
    public static Outcome<Settled> offer(Libation base, Libation offering, VesselLimits limits) {
        Run self = settle(offering);
        if (self.libation().isEmpty()) {
            // e.g. rotten flesh: nothing is left of the offering, the base stays as it is
            return checked(base, self.annulled(), limits);
        }
        if (base.isEmpty()) {
            return checked(self.libation(), self.annulled(), limits);
        }

        Joined joined = join(base, self.libation());
        return checked(Libation.fromKa(joined.chain(), joined.ka()), joined.annulled() + self.annulled(), limits);
    }

    /**
     * Joins a pour to the end of the stored libation, for the Nemset Jar. A pour is always a new addition: an identical chain is not merged
     * as a whole, its links meet at the contact point and stack, annul or append like any other chain. So Sap poured onto Sap is Sap × 2.
     * An empty stored libation takes the pour.
     *
     * @return the joined libation, or {@link Outcome.Blocked} with the limit that the result would exceed.
     */
    public static Outcome<Settled> pour(Libation stored, Libation pour, VesselLimits limits) {
        Joined joined = join(stored, pour, false);
        return checked(Libation.fromKa(joined.chain(), joined.ka()), joined.annulled(), limits);
    }

    /**
     * The join of {@link #pour} without the vessel limits, for keeping a pending pour in a broken item.
     */
    public static Libation pourUnchecked(Libation stored, Libation pour) {
        Joined joined = join(stored, pour, false);
        return Libation.fromKa(joined.chain(), joined.ka());
    }

    /**
     * Settles an unsettled libation on its own, by feeding its links one at a time, each with its share of the Ka.
     *
     * @return the settled libation and the Ka annulled while settling. Not limit checked.
     */
    public static Settled selfSettle(Libation libation) {
        Run run = settle(libation);
        return new Settled(run.libation(), run.annulled());
    }

    private static Run settle(Libation libation) {
        if (libation.isEmpty()) {
            return new Run(Libation.EMPTY, 0);
        }
        List<Link> links = mergeAdjacent(libation.chain().links());
        int weight = libation.chain().weight();
        Libation current = Libation.EMPTY;
        int annulled = 0;
        int assigned = 0;
        for (int index = 0; index < links.size(); index++) {
            Link link = links.get(index);
            boolean last = index == links.size() - 1;
            int share = last ? libation.ka() - assigned : Libation.share(libation.ka(), link.weight(), weight);
            assigned += share;
            Libation piece = Libation.fromKa(Chain.of(link), share);
            Joined joined = join(current, piece, false);
            annulled += joined.annulled();
            current = Libation.fromKa(joined.chain(), joined.ka());
        }
        return new Run(current, annulled);
    }

    /**
     * Stacks adjacent links of the same principle, so that {@code Silt · Silt} and {@code Silt²} settle to the same chain.
     */
    private static List<Link> mergeAdjacent(List<Link> links) {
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
     * Joins a settled piece to the end of the base, annulling, see the class documentation. Does not check limits and keeps the exact Ka.
     */
    static Joined join(Libation base, Libation piece) {
        return join(base, piece, true);
    }

    /**
     * @param mergeIdentical true to merge an identical chain as a whole batch, the Ka adds up. False to stack the links instead, as
     *                       self settling feeds single links, which must stack with an identical link (Silt followed by Silt becomes Silt x2).
     */
    private static Joined join(Libation base, Libation piece, boolean mergeIdentical) {
        if (base.isEmpty()) {
            return new Joined(piece.chain(), piece.ka(), 0);
        }
        if (piece.isEmpty()) {
            return new Joined(base.chain(), base.ka(), 0);
        }
        if (mergeIdentical && base.chain().equals(piece.chain())) {
            return new Joined(base.chain(), base.ka() + piece.ka(), 0);
        }

        List<Link> chain = new ArrayList<>(base.chain().links());
        List<Link> rest = new ArrayList<>(piece.chain().links());
        // The Ka of each side moves as links are annulled, the annulled Ka is the Ka that leaves both sides
        int baseKa = base.ka();
        int pieceKa = piece.ka();
        int annulled = 0;
        while (!rest.isEmpty()) {
            if (chain.isEmpty()) {
                chain.addAll(rest);
                break;
            }
            int lastIndex = chain.size() - 1;
            Link last = chain.get(lastIndex);
            Link first = rest.getFirst();

            if (Principles.isSame(last.principle(), first.principle())) {
                chain.set(lastIndex, new Link(last.principle(), last.multiplicity() + first.multiplicity()));
                rest.removeFirst();
                chain.addAll(rest);
                break;
            }

            if (Principles.isOpposed(last.principle(), first.principle())) {
                int k = Math.min(last.multiplicity(), first.multiplicity());
                int baseDestroyed = Libation.share(baseKa, k * last.principle().value().weight(), Chain.weightOf(chain));
                int pieceDestroyed = Libation.share(pieceKa, k * first.principle().value().weight(), Chain.weightOf(rest));
                annulled += baseDestroyed + pieceDestroyed;
                baseKa -= baseDestroyed;
                pieceKa -= pieceDestroyed;

                int remainingLast = last.multiplicity() - k;
                if (remainingLast > 0) {
                    chain.set(lastIndex, new Link(last.principle(), remainingLast));
                } else {
                    chain.removeLast();
                }
                int remainingFirst = first.multiplicity() - k;
                if (remainingFirst > 0) {
                    rest.set(0, new Link(first.principle(), remainingFirst));
                } else {
                    rest.removeFirst();
                }
                continue;
            }

            chain.addAll(rest);
            break;
        }

        return new Joined(new Chain(chain), baseKa + pieceKa, annulled);
    }

    private static Outcome<Settled> checked(Libation libation, int annulled, VesselLimits limits) {
        return limits.check(libation)
                .<Outcome<Settled>>map(Outcome.Blocked::new)
                .orElseGet(() -> new Outcome.Ok<>(new Settled(libation, annulled)));
    }
}
