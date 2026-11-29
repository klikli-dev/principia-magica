// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import com.klikli_dev.principiamagica.content.principle.Principles;

import java.util.ArrayList;
import java.util.List;

/**
 * Settling: how an offering joins a libation (dissolution in a Libation Slab), see the design notes.
 * <p>
 * The offering chain arrives at the end of the base chain. Then, at the contact point (last link of the base against first
 * link of the offering), repeatedly:
 * <ul>
 *     <li>same principle: the multiplicities are stacked, the rest of the offering is appended, done;</li>
 *     <li>opposed principles: k = min of both multiplicities is annulled on both sides, destroying
 *     {@code baseVolume × k × w + offeringVolume × k × w} per side. Emptied links are removed and the next links meet;</li>
 *     <li>otherwise: the rest of the offering is appended, done.</li>
 * </ul>
 * An offering whose chain is identical to the base chain is merged: the volumes add.
 * <p>
 * The Ka of the result is {@code baseKa + offeringKa − annulled}, the volume is {@code Ka / W}. Offerings whose chains are not
 * settled (e.g. rotten flesh {@code Sap · Ash}) are settled on their own first, by feeding their links one at a time with the
 * offering volume.
 * <p>
 * Pure logic, no world dependencies.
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
     * A joined chain with its exact Ka, before the volume is derived from the Ka (which floors).
     *
     * @param chain   the joined chain.
     * @param ka      the exact Ka of the joined chain.
     * @param annulled the Ka destroyed by annulment while joining.
     */
    record Joined(Chain chain, int ka, int annulled) {
    }

    private Settling() {
    }

    /**
     * Offers a libation to a base libation, the offering may be unsettled. The result is checked against the vessel limits.
     *
     * @param base     the libation already in the vessel, may be empty.
     * @param offering the libation to dissolve in.
     * @param limits   the limits of the vessel receiving the result.
     * @return the settled libation, or {@link Outcome.Blocked} with the limit that the result would exceed.
     */
    public static Outcome<Settled> offer(Libation base, Libation offering, VesselLimits limits) {
        Settled normalized = selfSettle(offering);
        if (normalized.libation().isEmpty()) {
            // e.g. rotten flesh: nothing is left of the offering, the base stays as it is
            return checked(base, normalized.annulledKa(), limits);
        }
        if (base.isEmpty()) {
            return checked(normalized.libation(), normalized.annulledKa(), limits);
        }

        Joined joined = join(base, normalized.libation());
        return checked(Libation.fromKa(joined.chain(), joined.ka()), joined.annulled() + normalized.annulledKa(), limits);
    }

    /**
     * Settles an unsettled libation on its own, by feeding its links one at a time with the same volume.
     *
     * @return the settled libation and the Ka annulled while settling. Not limit checked.
     */
    public static Settled selfSettle(Libation libation) {
        if (libation.isEmpty()) {
            return new Settled(Libation.EMPTY, 0);
        }
        Libation current = Libation.EMPTY;
        int annulled = 0;
        for (Link link : mergeAdjacent(libation.chain().links())) {
            Libation piece = new Libation(Chain.of(link), libation.volume());
            Joined joined = join(current, piece);
            annulled += joined.annulled();
            current = Libation.fromKa(joined.chain(), joined.ka());
        }
        return new Settled(current, annulled);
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
     * Joins a settled piece to the end of the base, see the class documentation. Does not check limits and keeps the exact Ka.
     */
    static Joined join(Libation base, Libation piece) {
        if (base.isEmpty()) {
            return new Joined(piece.chain(), piece.ka(), 0);
        }
        if (base.chain().equals(piece.chain())) {
            return new Joined(base.chain(), base.ka() + piece.ka(), 0);
        }

        List<Link> chain = new ArrayList<>(base.chain().links());
        List<Link> rest = new ArrayList<>(piece.chain().links());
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
                annulled += base.volume() * k * last.principle().value().weight()
                        + piece.volume() * k * first.principle().value().weight();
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

        return new Joined(new Chain(chain), base.ka() + piece.ka() - annulled, annulled);
    }

    private static Outcome<Settled> checked(Libation libation, int annulled, VesselLimits limits) {
        return limits.check(libation)
                .<Outcome<Settled>>map(Outcome.Blocked::new)
                .orElseGet(() -> new Outcome.Ok<>(new Settled(libation, annulled)));
    }
}
