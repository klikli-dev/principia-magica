// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.principle.Principles;
import net.minecraft.core.Holder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The alchemical operations that act on a libation inside a vessel: union, distillation and purification.
 * <p>
 * Everything is computed in Ka. Each operation runs once per pass, then dissipates a percentage of the Ka, the volumes follow from
 * the Ka. Where an operation splits a libation into two outputs, the byproduct takes its Ka share, {@code floor(Ka × w / W)}, and the
 * main output keeps the rest, so the two outputs add up to the input Ka before dissipation. Chains settle internally where the
 * operation created neighbours that stack. Opposed neighbours sit side by side and keep their Ka. Every operation checks the {@link VesselLimits}: if the result would exceed
 * them, the operation is blocked and the input is untouched.
 * <p>
 * Pure logic, no world dependencies.
 */
public final class Operations {

    public static final int UNION_DISSIPATION = 20;
    public static final int DISTILLATION_DISSIPATION = 5;
    public static final int PURIFICATION_DISSIPATION = 10;
    public static final int EXALTED_UNION_DISSIPATION = 30;
    public static final int FERMENTATION_DISSIPATION = 30;

    /**
     * The outcome of an operation that leaves two libations: the main libation that stays in the vessel and a second one, the
     * byproduct, that settles into a dregs jar below. Only the purification gives one: the purified unit.
     *
     * @param main      the libation that remains in the vessel.
     * @param byproduct the separate libation, {@link Libation#EMPTY} if there is none.
     */
    public record Split(Libation main, Libation byproduct) {
    }

    /**
     * The pair of neighbouring links that a union takes, and the compound it makes.
     *
     * @param index    the index of the first link of the pair.
     * @param compound the compound principle of the union.
     */
    private record PairAt(int index, Holder<Principle> compound) {
    }

    private Operations() {
    }

    /**
     * Union (Wabet Basin for light, Steeping Jar for dark): the first unitable pair of neighbouring primals from the front is
     * replaced by the compound of the polarity. The union conserves Ka, then {@value #UNION_DISSIPATION}% dissipates.
     * <p>
     * {@code Silt² · Ash} with light becomes {@code Silt · Shard}.
     *
     * @param input    the libation to act on.
     * @param polarity the polarity of the union, light or dark.
     * @param limits   the vessel limits the result must respect.
     */
    public static Outcome<Libation> union(Libation input, Principle.Polarity polarity, VesselLimits limits) {
        return uniteOnce(input, polarity, limits);
    }

    /**
     * Distillation (Alembic): the first link moves to the end of the chain and settles there, like an offering arriving at the end.
     * The moved link takes its Ka share, {@code floor(Ka × its weight / W)}, the rest keeps the others. {@value #DISTILLATION_DISSIPATION}%
     * dissipates.
     * <p>
     * {@code Ash · Silt} becomes {@code Silt · Ash}. Needs at least two links.
     *
     * @param input  the libation to act on.
     * @param limits the vessel limits the result must respect.
     */
    public static Outcome<Libation> distill(Libation input, VesselLimits limits) {
        if (input.isEmpty()) {
            return new Outcome.Blocked<>(Outcome.Reason.EMPTY);
        }
        List<Link> links = input.chain().links();
        if (links.size() < 2) {
            return new Outcome.Blocked<>(Outcome.Reason.TOO_FEW_LINKS);
        }
        int movedKa = Libation.share(input.ka(), links.getFirst().weight(), input.chain().weight());
        Libation rest = Libation.fromKa(new Chain(links.subList(1, links.size())), input.ka() - movedKa);
        Libation moved = Libation.fromKa(Chain.of(links.getFirst()), movedKa);
        Libation joined = Settling.join(rest, moved, true);
        return checked(Libation.fromKa(joined.chain(), dissipateKa(joined.ka(), DISTILLATION_DISSIPATION)), limits);
    }

    /**
     * Purification (Natron Bed): one unit is taken from the last link and becomes the byproduct, a libation of that principle. The
     * byproduct takes its Ka share, {@code floor(Ka × w / W)} of the unit's weight, the main chain keeps the rest. Both dissipate
     * {@value #PURIFICATION_DISSIPATION}%.
     * <p>
     * {@code Silt · Ash²} becomes {@code Silt · Ash} and {@code Ash}. The main chain may not become empty.
     *
     * @param input  the libation to act on.
     * @param limits the vessel limits the main chain must respect.
     */
    public static Outcome<Split> purify(Libation input, VesselLimits limits) {
        if (input.isEmpty()) {
            return new Outcome.Blocked<>(Outcome.Reason.EMPTY);
        }
        List<Link> links = new ArrayList<>(input.chain().links());
        int lastIndex = links.size() - 1;
        Link last = links.get(lastIndex);
        if (links.size() == 1 && last.multiplicity() == 1) {
            return new Outcome.Blocked<>(Outcome.Reason.MAIN_WOULD_EMPTY);
        }

        int unitWeight = last.principle().value().weight();
        int byproductKa = Libation.share(input.ka(), unitWeight, input.chain().weight());
        int mainKa = input.ka() - byproductKa;
        if (last.multiplicity() > 1) {
            links.set(lastIndex, new Link(last.principle(), last.multiplicity() - 1));
        } else {
            links.remove(lastIndex);
        }

        Libation main = Libation.fromKa(new Chain(links), dissipateKa(mainKa, PURIFICATION_DISSIPATION));
        Libation byproduct = Libation.fromKa(Chain.of(new Link(last.principle(), 1)), dissipateKa(byproductKa, PURIFICATION_DISSIPATION));
        // Dissipation can take a small main libation below one mB: the main would be lost, so the purification is blocked
        if (main.isEmpty()) {
            return new Outcome.Blocked<>(Outcome.Reason.MAIN_WOULD_EMPTY);
        }
        return checkedSplit(new Split(main, byproduct), limits);
    }

    /**
     * Exalted union (Lustral Basin for light, Abzu Basin for dark): the first neighbouring pair from the front that has an exalted union
     * with the polarity is replaced by the exalted principle, including the reconciliation of opposed primals. Ka is conserved, then
     * {@value #EXALTED_UNION_DISSIPATION}% dissipates.
     *
     * @param input    the libation to act on.
     * @param polarity the polarity of the union, light or dark.
     * @param limits   the vessel limits the result must respect.
     */
    public static Outcome<Libation> exaltedUnion(Libation input, Principle.Polarity polarity, VesselLimits limits) {
        if (input.isEmpty()) {
            return new Outcome.Blocked<>(Outcome.Reason.EMPTY);
        }
        List<Link> links = input.chain().links();
        for (int index = 0; index + 1 < links.size(); index++) {
            Optional<Holder<Principle>> exalted = Principles.exaltedUnion(links.get(index).principle(), links.get(index + 1).principle(), polarity);
            if (exalted.isPresent()) {
                List<Link> united = unite(links, new PairAt(index, exalted.get()));
                return checked(settleAndDissipate(united, input.ka(), EXALTED_UNION_DISSIPATION), limits);
            }
        }
        return new Outcome.Blocked<>(Outcome.Reason.NO_UNITABLE_PAIR);
    }

    /**
     * Fermentation (Fermenting Vat): the first link turns into its opposite, with the same multiplicity, and settles with its new
     * neighbour. {@value #FERMENTATION_DISSIPATION}% of the Ka dissipates.
     * <p>
     * {@code Silt · Gleam} becomes {@code Gleam²}. A first link without an opposite, an exalted principle, cannot be fermented.
     *
     * @param input  the libation to act on.
     * @param limits the vessel limits the result must respect.
     */
    public static Outcome<Libation> ferment(Libation input, VesselLimits limits) {
        if (input.isEmpty()) {
            return new Outcome.Blocked<>(Outcome.Reason.EMPTY);
        }
        List<Link> links = new ArrayList<>(input.chain().links());
        Link first = links.getFirst();
        Optional<Holder<Principle>> opposite = first.principle().value().opposite();
        if (opposite.isEmpty()) {
            return new Outcome.Blocked<>(Outcome.Reason.NO_OPPOSITE);
        }
        links.set(0, new Link(opposite.get(), first.multiplicity()));
        return checked(settleAndDissipate(links, input.ka(), FERMENTATION_DISSIPATION), limits);
    }

    /**
     * @return the Ka after dissipating the given percentage: {@code floor(ka × (100 − percent) / 100)}.
     */
    public static int dissipateKa(int ka, int percent) {
        return (int) ((long) ka * (100 - percent) / 100);
    }

    /**
     * Unites the first unitable pair, settles, dissipates and checks the limits.
     */
    private static Outcome<Libation> uniteOnce(Libation input, Principle.Polarity polarity, VesselLimits limits) {
        if (input.isEmpty()) {
            return new Outcome.Blocked<>(Outcome.Reason.EMPTY);
        }
        Optional<PairAt> pair = firstUnitable(input.chain().links(), polarity);
        if (pair.isEmpty()) {
            return new Outcome.Blocked<>(Outcome.Reason.NO_UNITABLE_PAIR);
        }
        List<Link> united = unite(input.chain().links(), pair.get());
        return checked(settleAndDissipate(united, input.ka(), UNION_DISSIPATION), limits);
    }

    /**
     * @return the first pair of neighbouring primals, from the front, that unions with the polarity.
     */
    private static Optional<PairAt> firstUnitable(List<Link> links, Principle.Polarity polarity) {
        for (int index = 0; index + 1 < links.size(); index++) {
            Link a = links.get(index);
            Link b = links.get(index + 1);
            if (!a.principle().value().isPrimal() || !b.principle().value().isPrimal()) {
                continue;
            }
            Optional<Holder<Principle>> compound = Principles.union(a.principle(), b.principle(), polarity);
            if (compound.isEmpty()) {
                continue;
            }
            return Optional.of(new PairAt(index, compound.get()));
        }
        return Optional.empty();
    }

    /**
     * Replaces the pair by the compound. The shared multiplicity becomes the compound, the rest of the larger side stays on its side.
     */
    private static List<Link> unite(List<Link> links, PairAt pair) {
        Link a = links.get(pair.index());
        Link b = links.get(pair.index() + 1);
        int shared = Math.min(a.multiplicity(), b.multiplicity());
        List<Link> chain = new ArrayList<>(links.subList(0, pair.index()));
        if (a.multiplicity() > shared) {
            chain.add(new Link(a.principle(), a.multiplicity() - shared));
        }
        chain.add(new Link(pair.compound(), shared));
        if (b.multiplicity() > shared) {
            chain.add(new Link(b.principle(), b.multiplicity() - shared));
        }
        chain.addAll(links.subList(pair.index() + 2, links.size()));
        return chain;
    }

    /**
     * Merges the adjacent links of the chain, then dissipates the percentage and derives the volume. Opposed principles do not annul, so the only change an operation makes to the chain is the stacking of equal neighbours.
     */
    private static Libation settleAndDissipate(List<Link> links, int ka, int percent) {
        Chain chain = new Chain(Settling.mergeAdjacent(links));
        return Libation.fromKa(chain, dissipateKa(ka, percent));
    }

    private static Outcome<Libation> checked(Libation result, VesselLimits limits) {
        return limits.check(result)
                .<Outcome<Libation>>map(Outcome.Blocked::new)
                .orElseGet(() -> new Outcome.Ok<>(result));
    }

    private static Outcome<Split> checkedSplit(Split result, VesselLimits limits) {
        return limits.check(result.main())
                .or(() -> limits.check(result.byproduct()))
                .<Outcome<Split>>map(Outcome.Blocked::new)
                .orElseGet(() -> new Outcome.Ok<>(result));
    }
}
