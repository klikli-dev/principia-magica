// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import com.klikli_dev.principiamagica.content.principle.Principles;
import com.klikli_dev.principiamagica.registry.PrincipleRegistry;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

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
 * Sealing (the Libation Slab technique): instead of annulling, opposed principles at a contact are kept apart by a Bitumen link.
 * Each sealed contact spends {@value #BITUMEN_PER_CONTACT} mB of Bitumen charge and adds its Ka ({@value #BITUMEN_KA_PER_CONTACT}) to the
 * result. Without enough charge the offering waits.
 * <p>
 * The Ka of the result is {@code baseKa + offeringKa − annulled (+ sealed Ka)}, the volume is {@code Ka / W}. Offerings whose chains
 * are not settled (e.g. rotten flesh {@code Sap · Ash}) are settled on their own first, by feeding their links one at a time with
 * the offering volume.
 * <p>
 * Pure logic, apart from the Bitumen principle that sealing inserts.
 */
public final class Settling {

    /**
     * Bitumen charge that one sealed contact spends, in mB.
     */
    public static final int BITUMEN_PER_CONTACT = 50;
    /**
     * Ka that one sealed contact adds: the charge in mB times the weight of Bitumen (2).
     */
    public static final int BITUMEN_KA_PER_CONTACT = BITUMEN_PER_CONTACT * 2;

    /**
     * A successful settling.
     *
     * @param libation   the resulting libation (empty if everything annulled).
     * @param annulledKa the Ka destroyed by annulment, including the annulment of the offering's own unsettled parts.
     * @param bitumenMb  the Bitumen charge spent on sealed contacts, in mB. Zero when not sealing.
     */
    public record Settled(Libation libation, int annulledKa, int bitumenMb) {
    }

    /**
     * A joined chain with its exact Ka, before the volume is derived from the Ka (which floors).
     *
     * @param chain    the joined chain.
     * @param ka       the exact Ka of the joined chain.
     * @param annulled the Ka destroyed by annulment while joining.
     * @param seal     the sealing state after joining, null when not sealing.
     * @param blocked  true if a sealed contact needs more Bitumen charge than there is.
     */
    record Joined(Chain chain, int ka, int annulled, @Nullable Seal seal, boolean blocked) {
    }

    /**
     * The Bitumen charge of one offering, and how many contacts it already sealed.
     *
     * @param charge the Bitumen charge available, in mB.
     * @param used   the number of contacts sealed so far.
     */
    record Seal(int charge, int used) {

        boolean canSeal() {
            return (this.used + 1) * BITUMEN_PER_CONTACT <= this.charge;
        }

        Seal sealed() {
            return new Seal(this.charge, this.used + 1);
        }

        int spent() {
            return this.used * BITUMEN_PER_CONTACT;
        }
    }

    /**
     * The result of settling an offering on its own, see {@link #selfSettle}.
     */
    private record Run(Libation libation, int annulled, @Nullable Seal seal, boolean blocked) {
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
        return offer(base, offering, limits, Optional.empty());
    }

    /**
     * Offers a libation to a base libation. If {@code bitumenCharge} is present, the settling seals opposed contacts with Bitumen
     * instead of annulling them, spending the charge. Without enough charge the offering is blocked with {@link Outcome.Reason#NO_BITUMEN}.
     *
     * @param base           the libation already in the vessel, may be empty.
     * @param offering       the libation to dissolve in.
     * @param limits         the limits of the vessel receiving the result.
     * @param bitumenCharge  the Bitumen charge in mB if sealing, empty to annul.
     * @return the settled libation with the charge it spent, or the reason it is blocked.
     */
    public static Outcome<Settled> offer(Libation base, Libation offering, VesselLimits limits, Optional<Integer> bitumenCharge) {
        Seal seal = bitumenCharge.map(charge -> new Seal(charge, 0)).orElse(null);
        Run self = selfSettle(offering, seal);
        if (self.blocked()) {
            return new Outcome.Blocked<>(Outcome.Reason.NO_BITUMEN);
        }
        if (self.libation().isEmpty()) {
            // e.g. rotten flesh: nothing is left of the offering, the base stays as it is
            return checked(base, self.annulled(), self.seal(), limits);
        }
        if (base.isEmpty()) {
            return checked(self.libation(), self.annulled(), self.seal(), limits);
        }

        Joined joined = join(base, self.libation(), self.seal());
        if (joined.blocked()) {
            return new Outcome.Blocked<>(Outcome.Reason.NO_BITUMEN);
        }
        return checked(Libation.fromKa(joined.chain(), joined.ka()), joined.annulled() + self.annulled(), joined.seal(), limits);
    }

    /**
     * Settles an unsettled libation on its own, by feeding its links one at a time with the same volume.
     *
     * @return the settled libation and the Ka annulled while settling. Not limit checked.
     */
    public static Settled selfSettle(Libation libation) {
        Run run = selfSettle(libation, null);
        return new Settled(run.libation(), run.annulled(), 0);
    }

    private static Run selfSettle(Libation libation, @Nullable Seal seal) {
        if (libation.isEmpty()) {
            return new Run(Libation.EMPTY, 0, seal, false);
        }
        Libation current = Libation.EMPTY;
        int annulled = 0;
        for (Link link : mergeAdjacent(libation.chain().links())) {
            Libation piece = new Libation(Chain.of(link), libation.volume());
            Joined joined = join(current, piece, seal);
            if (joined.blocked()) {
                return new Run(current, annulled, joined.seal(), true);
            }
            annulled += joined.annulled();
            seal = joined.seal();
            current = Libation.fromKa(joined.chain(), joined.ka());
        }
        return new Run(current, annulled, seal, false);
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
        return join(base, piece, null);
    }

    /**
     * Joins a piece to the end of the base. With a seal, an opposed contact is sealed with a Bitumen link instead of annulled, as long
     * as the seal has charge for it.
     */
    static Joined join(Libation base, Libation piece, @Nullable Seal seal) {
        if (base.isEmpty()) {
            return new Joined(piece.chain(), piece.ka(), 0, seal, false);
        }
        if (base.chain().equals(piece.chain())) {
            return new Joined(base.chain(), base.ka() + piece.ka(), 0, seal, false);
        }

        List<Link> chain = new ArrayList<>(base.chain().links());
        List<Link> rest = new ArrayList<>(piece.chain().links());
        int annulled = 0;
        int sealedKa = 0;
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
                if (seal != null) {
                    if (!seal.canSeal()) {
                        return new Joined(new Chain(chain), base.ka() + piece.ka(), annulled, seal, true);
                    }
                    // Bitumen keeps the two apart: both sides stay as they are and the rest follows the Bitumen
                    chain.add(new Link(PrincipleRegistry.BITUMEN, 1));
                    sealedKa += BITUMEN_KA_PER_CONTACT;
                    seal = seal.sealed();
                    chain.addAll(rest);
                    break;
                }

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

        return new Joined(new Chain(chain), base.ka() + piece.ka() - annulled + sealedKa, annulled, seal, false);
    }

    private static Outcome<Settled> checked(Libation libation, int annulled, @Nullable Seal seal, VesselLimits limits) {
        int bitumen = seal == null ? 0 : seal.spent();
        return limits.check(libation)
                .<Outcome<Settled>>map(Outcome.Blocked::new)
                .orElseGet(() -> new Outcome.Ok<>(new Settled(libation, annulled, bitumen)));
    }
}
