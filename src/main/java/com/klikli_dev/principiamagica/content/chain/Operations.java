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
 * Each operation runs once per pass, then dissipates a percentage of the Ka. Chains settle internally where the operation
 * created neighbours that stack or annul (same volume on both sides). Every operation checks the {@link VesselLimits}: if the
 * result would exceed them, the operation is blocked and the input is untouched.
 * <p>
 * Pure logic, no world dependencies.
 */
public final class Operations {

    public static final int UNION_DISSIPATION = 20;
    public static final int DISTILLATION_DISSIPATION = 10;
    public static final int PURIFICATION_DISSIPATION = 10;

    /**
     * Result of {@link #purify}.
     *
     * @param main      the libation that remains in the vessel.
     * @param byproduct the unit of the purified principle, as its own libation with the same volume.
     */
    public record Purification(Libation main, Libation byproduct) {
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
        if (input.isEmpty()) {
            return new Outcome.Blocked<>(Outcome.Reason.EMPTY);
        }
        List<Link> links = input.chain().links();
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
            int shared = Math.min(a.multiplicity(), b.multiplicity());
            List<Link> chain = new ArrayList<>(links.subList(0, index));
            if (a.multiplicity() - shared > 0) {
                chain.add(new Link(a.principle(), a.multiplicity() - shared));
            }
            chain.add(new Link(compound.get(), shared));
            if (b.multiplicity() - shared > 0) {
                chain.add(new Link(b.principle(), b.multiplicity() - shared));
            }
            chain.addAll(links.subList(index + 2, links.size()));

            int volume = input.volume();
            int ka = input.ka();
            SettledChain settled = settleInternally(chain, volume, ka);
            int dissipated = dissipateKa(settled.ka(), UNION_DISSIPATION);
            return checked(Libation.fromKa(settled.chain(), dissipated), limits);
        }
        return new Outcome.Blocked<>(Outcome.Reason.NO_UNITABLE_PAIR);
    }

    /**
     * Distillation (Alembic): the first link moves to the end of the chain and settles there, like an offering arriving at the end.
     * {@value #DISTILLATION_DISSIPATION}% dissipates.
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
        Libation rest = new Libation(new Chain(links.subList(1, links.size())), input.volume());
        Libation moved = new Libation(Chain.of(links.getFirst()), input.volume());
        Settling.Joined joined = Settling.join(rest, moved);
        int dissipated = dissipateKa(joined.ka(), DISTILLATION_DISSIPATION);
        return checked(Libation.fromKa(joined.chain(), dissipated), limits);
    }

    /**
     * Purification (Natron Bed): one unit is taken from the last link and becomes the byproduct, a libation of that principle with
     * the same volume. The main chain keeps the same volume minus that unit. Both dissipate {@value #PURIFICATION_DISSIPATION}%.
     * <p>
     * {@code Silt · Ash²} becomes {@code Silt · Ash} and {@code Ash}. The main chain may not become empty.
     *
     * @param input  the libation to act on.
     * @param limits the vessel limits the main chain must respect.
     */
    public static Outcome<Purification> purify(Libation input, VesselLimits limits) {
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
        int volume = input.volume();
        int mainKa = volume * (input.chain().weight() - unitWeight);
        int byproductKa = volume * unitWeight;
        if (last.multiplicity() > 1) {
            links.set(lastIndex, new Link(last.principle(), last.multiplicity() - 1));
        } else {
            links.remove(lastIndex);
        }

        Libation main = Libation.fromKa(new Chain(links), dissipateKa(mainKa, PURIFICATION_DISSIPATION));
        Libation byproduct = Libation.fromKa(Chain.of(new Link(last.principle(), 1)), dissipateKa(byproductKa, PURIFICATION_DISSIPATION));
        Optional<Outcome.Reason> limitFailure = limits.check(main).or(() -> limits.check(byproduct));
        if (limitFailure.isPresent()) {
            return new Outcome.Blocked<>(limitFailure.get());
        }
        return new Outcome.Ok<>(new Purification(main, byproduct));
    }

    /**
     * @return the Ka after dissipating the given percentage: {@code floor(ka × (100 − percent) / 100)}.
     */
    public static int dissipateKa(int ka, int percent) {
        return ka * (100 - percent) / 100;
    }

    /**
     * A chain with its exact Ka after internal settling.
     */
    private record SettledChain(Chain chain, int ka) {
    }

    /**
     * Settles neighbours of a chain of uniform volume: equal neighbours stack, opposed neighbours annul k = min of both
     * multiplicities on both sides, destroying {@code volume × k × (wa + wb)} Ka. Repeats until nothing changes.
     */
    private static SettledChain settleInternally(List<Link> chain, int volume, int ka) {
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
                    remainingKa -= volume * k * (a.principle().value().weight() + b.principle().value().weight());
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
}
