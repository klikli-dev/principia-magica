// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.chain;

import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.principle.Principles;
import net.minecraft.core.Holder;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The alchemical operations that act on a libation inside a vessel: union, distillation, purification and their techniques.
 * <p>
 * Everything is computed in Ka. Each operation runs once per pass, then dissipates a percentage of the Ka, the volumes follow from
 * the Ka. Where an operation splits a libation into two outputs, the byproduct takes its Ka share, {@code floor(Ka × w / W)}, and the
 * main output keeps the rest, so the two outputs add up to the input Ka before dissipation. Chains settle internally where the
 * operation created neighbours that stack or annul. Every operation checks the {@link VesselLimits}: if the result would exceed
 * them, the operation is blocked and the input is untouched.
 * <p>
 * Pure logic, no world dependencies.
 */
public final class Operations {

    public static final int UNION_DISSIPATION = 20;
    public static final int DISTILLATION_DISSIPATION = 10;
    public static final int PURIFICATION_DISSIPATION = 10;

    /**
     * The outcome of an operation that leaves two libations: the main libation that stays in the vessel and a second one, the
     * byproduct, that settles into a dregs jar below. Purification gives the purified unit, the balanced union the remnant.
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

    /**
     * The chain after a union, with the remnant of the larger side kept in place.
     *
     * @param chain        the chain with the pair replaced by the compound, and the remnant (if any) on its side.
     * @param remnantIndex the index of the remnant in {@code chain}, or -1 if the pair had no remnant.
     */
    private record Unite(List<Link> chain, int remnantIndex) {

        private @Nullable Link remnant() {
            return this.remnantIndex < 0 ? null : this.chain.get(this.remnantIndex);
        }
    }

    /**
     * A chain with its exact Ka after internal settling.
     */
    private record SettledChain(Chain chain, int ka) {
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
        return uniteOnce(input, polarity, null, limits);
    }

    /**
     * Directed union (Wabet Basin and Steeping Jar technique): unites the first neighbouring pair that makes the filter Compound,
     * instead of the first unitable pair. The rest works as {@link #union}.
     * <p>
     * {@code Sap · Silt · Ash} with the filter Shard (light) becomes {@code Sap · Shard}. Blocked without a filter, if the filter is
     * not a Compound of the polarity, or if no pair makes it.
     *
     * @param input    the libation to act on.
     * @param polarity the polarity of the vessel.
     * @param filter   the filter principle, or null if the vessel has none.
     * @param limits   the vessel limits the result must respect.
     */
    public static Outcome<Libation> directed(Libation input, Principle.Polarity polarity, @Nullable Holder<Principle> filter, VesselLimits limits) {
        if (input.isEmpty()) {
            return new Outcome.Blocked<>(Outcome.Reason.EMPTY);
        }
        if (filter == null || filter.value().isPrimal() || filter.value().polarity().orElse(null) != polarity) {
            return new Outcome.Blocked<>(Outcome.Reason.NO_FILTER);
        }
        return uniteOnce(input, polarity, filter, limits);
    }

    /**
     * Balanced union (Wabet Basin and Steeping Jar technique): unites the first unitable pair as {@link #union} does, but the
     * remnant of the larger side is drawn off as a separate libation instead of staying in the chain.
     * <p>
     * The byproduct takes the Ka share of the remnant, {@code byproductKa = floor(Ka × remnant weight / W)}, the main libation keeps
     * {@code Ka − byproductKa}. Both dissipate {@value #UNION_DISSIPATION}%. Without a remnant the byproduct is empty.
     * <p>
     * {@code Silt² · Ash} (Ka 3000 at 1000 mB) with light becomes {@code Shard} and the byproduct {@code Silt}.
     *
     * @param input    the libation to act on.
     * @param polarity the polarity of the union, light or dark.
     * @param limits   the vessel limits both outputs must respect.
     */
    public static Outcome<Split> balanced(Libation input, Principle.Polarity polarity, VesselLimits limits) {
        if (input.isEmpty()) {
            return new Outcome.Blocked<>(Outcome.Reason.EMPTY);
        }
        Optional<PairAt> pair = firstUnitable(input.chain().links(), polarity, null);
        if (pair.isEmpty()) {
            return new Outcome.Blocked<>(Outcome.Reason.NO_UNITABLE_PAIR);
        }
        Unite united = unite(input.chain().links(), pair.get());
        Link remnant = united.remnant();
        if (remnant == null) {
            Libation main = settleAndDissipate(united.chain(), input.ka(), UNION_DISSIPATION);
            return checkedSplit(new Split(main, Libation.EMPTY), limits);
        }

        List<Link> mainLinks = new ArrayList<>(united.chain());
        mainLinks.remove(united.remnantIndex());
        int byproductKa = Libation.share(input.ka(), remnant.weight(), input.chain().weight());
        int mainKa = input.ka() - byproductKa;
        SettledChain settled = settleInternally(mainLinks, mainKa);
        Libation main = Libation.fromKa(settled.chain(), dissipateKa(settled.ka(), UNION_DISSIPATION));
        Libation byproduct = Libation.fromKa(Chain.of(remnant), dissipateKa(byproductKa, UNION_DISSIPATION));
        return checkedSplit(new Split(main, byproduct), limits);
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
        Settling.Joined joined = Settling.join(rest, moved);
        return checked(Libation.fromKa(joined.chain(), dissipateKa(joined.ka(), DISTILLATION_DISSIPATION)), limits);
    }

    /**
     * Reverse distillation (Alembic technique): the last link moves to the front and settles against the link that was first.
     * {@value #DISTILLATION_DISSIPATION}% dissipates, as for {@link #distill}.
     * <p>
     * {@code Silt · Sap · Silt} becomes {@code Silt² · Sap}. Needs at least two links.
     *
     * @param input  the libation to act on.
     * @param limits the vessel limits the result must respect.
     */
    public static Outcome<Libation> reverse(Libation input, VesselLimits limits) {
        if (input.isEmpty()) {
            return new Outcome.Blocked<>(Outcome.Reason.EMPTY);
        }
        List<Link> links = input.chain().links();
        if (links.size() < 2) {
            return new Outcome.Blocked<>(Outcome.Reason.TOO_FEW_LINKS);
        }
        List<Link> reversed = new ArrayList<>();
        reversed.add(links.getLast());
        reversed.addAll(links.subList(0, links.size() - 1));
        return checked(settleAndDissipate(reversed, input.ka(), DISTILLATION_DISSIPATION), limits);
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
     * @return the Ka after dissipating the given percentage: {@code floor(ka × (100 − percent) / 100)}.
     */
    public static int dissipateKa(int ka, int percent) {
        return (int) ((long) ka * (100 - percent) / 100);
    }

    /**
     * Unites the first unitable pair (or the first pair that makes the wanted compound), settles, dissipates and checks the limits.
     */
    private static Outcome<Libation> uniteOnce(Libation input, Principle.Polarity polarity, @Nullable Holder<Principle> wanted, VesselLimits limits) {
        if (input.isEmpty()) {
            return new Outcome.Blocked<>(Outcome.Reason.EMPTY);
        }
        Optional<PairAt> pair = firstUnitable(input.chain().links(), polarity, wanted);
        if (pair.isEmpty()) {
            return new Outcome.Blocked<>(Outcome.Reason.NO_UNITABLE_PAIR);
        }
        Unite united = unite(input.chain().links(), pair.get());
        return checked(settleAndDissipate(united.chain(), input.ka(), UNION_DISSIPATION), limits);
    }

    /**
     * @return the first pair of neighbouring primals, from the front, that unions with the polarity. If wanted is set, only the pair
     * that makes that compound counts.
     */
    private static Optional<PairAt> firstUnitable(List<Link> links, Principle.Polarity polarity, @Nullable Holder<Principle> wanted) {
        for (int index = 0; index + 1 < links.size(); index++) {
            Link a = links.get(index);
            Link b = links.get(index + 1);
            if (!a.principle().value().isPrimal() || !b.principle().value().isPrimal()) {
                continue;
            }
            Optional<Holder<Principle>> compound = Principles.union(a.principle(), b.principle(), polarity);
            if (compound.isEmpty() || (wanted != null && !Principles.isSame(compound.get(), wanted))) {
                continue;
            }
            return Optional.of(new PairAt(index, compound.get()));
        }
        return Optional.empty();
    }

    /**
     * Replaces the pair by the compound. The shared multiplicity becomes the compound, the rest of the larger side stays on its side.
     */
    private static Unite unite(List<Link> links, PairAt pair) {
        Link a = links.get(pair.index());
        Link b = links.get(pair.index() + 1);
        int shared = Math.min(a.multiplicity(), b.multiplicity());
        List<Link> chain = new ArrayList<>(links.subList(0, pair.index()));
        int remnantIndex = -1;
        if (a.multiplicity() > shared) {
            remnantIndex = chain.size();
            chain.add(new Link(a.principle(), a.multiplicity() - shared));
        }
        chain.add(new Link(pair.compound(), shared));
        if (b.multiplicity() > shared) {
            remnantIndex = chain.size();
            chain.add(new Link(b.principle(), b.multiplicity() - shared));
        }
        chain.addAll(links.subList(pair.index() + 2, links.size()));
        return new Unite(chain, remnantIndex);
    }

    /**
     * Settles the chain internally at the Ka it has, then dissipates the percentage and derives the volume.
     */
    private static Libation settleAndDissipate(List<Link> links, int ka, int percent) {
        SettledChain settled = settleInternally(links, ka);
        return Libation.fromKa(settled.chain(), dissipateKa(settled.ka(), percent));
    }

    /**
     * Settles neighbours of a chain: equal neighbours stack, opposed neighbours annul k = min of both multiplicities on both sides.
     * The annulment destroys the Ka share {@code ka × k × (wa + wb) / W}, rounded down, where W is the weight of the chain as it is
     * before the annulment. Repeats until nothing changes.
     */
    private static SettledChain settleInternally(List<Link> chain, int ka) {
        List<Link> links = new ArrayList<>(chain);
        int remainingKa = ka;
        boolean changed = true;
        while (changed) {
            changed = false;
            for (int index = 0; index + 1 < links.size(); index++) {
                Link a = links.get(index);
                Link b = links.get(index + 1);
                if (Principles.isSame(a.principle(), b.principle())) {
                    links.set(index, new Link(a.principle(), a.multiplicity() + b.multiplicity()));
                    links.remove(index + 1);
                    changed = true;
                    break;
                }
                if (Principles.isOpposed(a.principle(), b.principle())) {
                    int k = Math.min(a.multiplicity(), b.multiplicity());
                    int destroyed = Libation.share(remainingKa, k * (a.principle().value().weight() + b.principle().value().weight()), Chain.weightOf(links));
                    remainingKa -= destroyed;
                    List<Link> replacement = new ArrayList<>();
                    if (a.multiplicity() - k > 0) {
                        replacement.add(new Link(a.principle(), a.multiplicity() - k));
                    }
                    if (b.multiplicity() - k > 0) {
                        replacement.add(new Link(b.principle(), b.multiplicity() - k));
                    }
                    links.subList(index, index + 2).clear();
                    links.addAll(index, replacement);
                    changed = true;
                    break;
                }
            }
        }
        return new SettledChain(new Chain(links), remainingKa);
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
