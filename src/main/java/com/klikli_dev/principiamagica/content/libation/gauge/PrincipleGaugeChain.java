// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.gauge;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.chain.VesselLimits;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.principle.Principles;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import net.minecraft.core.Holder;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Pure helper for building, normalizing, validating, and matching Principle Gauge {@link Chain} filters.
 * Keeps adjacent identical links stacked like Settling so chains configured in the picker match vessel chains.
 */
public final class PrincipleGaugeChain {

    public static final int MAX_LINKS = 24;
    public static final int MAX_MULTIPLICITY = VesselLimits.T3.maxMultiplicity();

    /**
     * Reads both the legacy single-principle string form and the {@link Chain} list form; always writes {@link Chain}.
     */
    public static final Codec<Chain> FILTER_CODEC = Codec.either(
            PrincipiaMagicaRegistries.PRINCIPLE.holderByNameCodec(),
            Chain.CODEC
    ).xmap(
            either -> either.map(principle -> Chain.of(new Link(principle, 1)), chain -> chain),
            Either::right
    );

    private PrincipleGaugeChain() {
    }

    /**
     * Appends one unit of a principle to the end of the chain. If the last link already holds that principle,
     * its multiplicity is incremented (up to {@link #MAX_MULTIPLICITY}); otherwise a new link is appended (up to {@link #MAX_LINKS}).
     *
     * @return the updated chain, or empty if the chain or link multiplicity limit would be exceeded
     */
    public static Optional<Chain> append(Chain current, Holder<Principle> principle) {
        List<Link> next = new ArrayList<>(current.links());
        if (!next.isEmpty() && Principles.isSame(next.getLast().principle(), principle)) {
            Link last = next.getLast();
            if (last.multiplicity() >= MAX_MULTIPLICITY) {
                return Optional.empty();
            }
            next.set(next.size() - 1, new Link(last.principle(), last.multiplicity() + 1));
            return Optional.of(new Chain(next));
        }
        if (next.size() >= MAX_LINKS) {
            return Optional.empty();
        }
        next.add(new Link(principle, 1));
        return Optional.of(new Chain(next));
    }

    /**
     * @return true if appending one unit of {@code principle} is within the gauge chain limits
     */
    public static boolean canAppend(Chain current, Holder<Principle> principle) {
        return append(current, principle).isPresent();
    }

    /**
     * Decrements the multiplicity of the link at {@code index}, removing the link if it drops to zero
     * and merging any newly adjacent identical links.
     */
    public static Chain decrementAt(Chain current, int index) {
        if (index < 0 || index >= current.length()) {
            return current;
        }
        List<Link> next = new ArrayList<>(current.links());
        Link link = next.get(index);
        if (link.multiplicity() > 1) {
            next.set(index, new Link(link.principle(), link.multiplicity() - 1));
            return new Chain(next);
        }
        next.remove(index);
        return normalize(next);
    }

    /**
     * Removes the link at {@code index} completely, merging any newly adjacent identical links.
     */
    public static Chain removeAt(Chain current, int index) {
        if (index < 0 || index >= current.length()) {
            return current;
        }
        List<Link> next = new ArrayList<>(current.links());
        next.remove(index);
        return normalize(next);
    }

    /**
     * Merges adjacent links of the same principle, clamping merged multiplicities to {@link #MAX_MULTIPLICITY}.
     */
    public static Chain normalize(List<Link> links) {
        if (links.isEmpty()) {
            return Chain.EMPTY;
        }
        List<Link> merged = new ArrayList<>();
        for (Link link : links) {
            int lastIndex = merged.size() - 1;
            if (lastIndex >= 0 && Principles.isSame(merged.get(lastIndex).principle(), link.principle())) {
                Link last = merged.get(lastIndex);
                int combined = Math.min(MAX_MULTIPLICITY, last.multiplicity() + link.multiplicity());
                merged.set(lastIndex, new Link(last.principle(), combined));
            } else {
                merged.add(new Link(link.principle(), Math.min(MAX_MULTIPLICITY, link.multiplicity())));
            }
        }
        return new Chain(merged);
    }

    /**
     * @return true if the chain satisfies gauge limits and every link refers to a registered principle
     */
    public static boolean isValid(Chain chain) {
        if (chain.length() > MAX_LINKS) {
            return false;
        }
        for (Link link : chain.links()) {
            if (link.multiplicity() < 1 || link.multiplicity() > MAX_MULTIPLICITY) {
                return false;
            }
            if (PrincipiaMagicaRegistries.PRINCIPLE.getKey(link.principle().value()) == null) {
                return false;
            }
        }
        return true;
    }

    /**
     * @return true if both chains hold the exact same sequence of principles and multiplicities
     */
    public static boolean sameChain(Chain first, Chain second) {
        if (first.length() != second.length()) {
            return false;
        }
        for (int i = 0; i < first.length(); i++) {
            Link a = first.links().get(i);
            Link b = second.links().get(i);
            if (!Principles.isSame(a.principle(), b.principle()) || a.multiplicity() != b.multiplicity()) {
                return false;
            }
        }
        return true;
    }

    /**
     * @return true if any link in {@code chain} matches {@code principle}
     */
    public static boolean containsPrinciple(Chain chain, Holder<Principle> principle) {
        for (Link link : chain.links()) {
            if (Principles.isSame(link.principle(), principle)) {
                return true;
            }
        }
        return false;
    }
}
