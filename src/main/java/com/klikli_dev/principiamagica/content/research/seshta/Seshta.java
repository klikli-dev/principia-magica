// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.seshta;

import com.klikli_dev.principiamagica.content.chain.Link;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.util.StringRepresentable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A seshta: the principle sequence that research of a subject is made of, see the {@code principiamagica:seshta} datapack registry.
 * <p>
 * The sequence is the hidden truth. Some of its positions are gaps: the server picks them per player with {@link SeshtaGaps}, and the
 * principle of a gap is only revealed by solving it. Links may carry a multiplicity, which expands to consecutive positions: all
 * indices (in {@link #linking()}, and in the positions of gaps) refer to the expanded sequence, see {@link #principles()}.
 * <p>
 * The network codec {@link #NETWORK_CODEC} leaves the sequence out, so the hidden principles are never sent to clients. Clients learn
 * the revealed principles from the menu instead.
 *
 * @param subject   the book entry the seshta is for, for display.
 * @param sequence  the principle sequence, with multiplicities. Empty on clients, see {@link #NETWORK_CODEC}.
 * @param linking   the indices of the linking principles, which are the joins of the readings. Gaps are weighted toward them.
 * @param gaps      how many positions are hidden.
 * @param tier      the tier, decides which principles can be gaps, see {@link #isEligible}.
 * @param fact      the Modonomicon research fact granted when the seshta is solved and read.
 */
public record Seshta(Identifier subject, List<Link> sequence, List<Integer> linking, int gaps, Tier tier, Identifier fact) {

    /**
     * The tier of a seshta. T1 gaps are primal or compound principles, T2 and T3 may also be exalted.
     * <p>
     * Every tier keeps {@link #anchors} eligible positions visible by default: a seshta without an explicit gap count hides every eligible
     * position but its anchors, see {@link #defaultGaps}.
     */
    public enum Tier implements StringRepresentable {
        T1(1),
        T2(2),
        T3(2);

        public static final Codec<Tier> CODEC = StringRepresentable.fromEnum(Tier::values);

        /**
         * The number of eligible positions a seshta of the tier leaves visible by default.
         */
        private final int anchors;

        Tier(int anchors) {
            this.anchors = anchors;
        }

        public int anchors() {
            return this.anchors;
        }

        @Override
        public String getSerializedName() {
            return this.name().toLowerCase(Locale.ROOT);
        }
    }

    /**
     * The datapack form. The {@code gaps} field is optional: without it the seshta hides the default count, see {@link #defaultGaps}. When
     * encoding, the field is left out if the count is the default, so a datapack only states a count it overrides.
     */
    public static final Codec<Seshta> CODEC = RecordCodecBuilder.<Seshta>create(instance -> instance.group(
            Identifier.CODEC.fieldOf("subject").forGetter(Seshta::subject),
            Link.CODEC.listOf().fieldOf("sequence").forGetter(Seshta::sequence),
            Codec.INT.listOf().optionalFieldOf("linking", List.of()).forGetter(Seshta::linking),
            Codec.INT.optionalFieldOf("gaps").forGetter(seshta ->
                    Optional.of(seshta.gaps()).filter(gaps -> gaps != defaultGaps(seshta.tier(), seshta.sequence()))),
            Tier.CODEC.fieldOf("tier").forGetter(Seshta::tier),
            Identifier.CODEC.fieldOf("fact").forGetter(Seshta::fact)
    ).apply(instance, (subject, sequence, linking, gaps, tier, fact) -> new Seshta(subject, sequence, linking,
            gaps.orElseGet(() -> defaultGaps(tier, sequence)), tier, fact)
    )).validate(Seshta::validate);

    /**
     * What clients receive: everything but the hidden sequence, so the sequence is empty on clients.
     */
    public static final Codec<Seshta> NETWORK_CODEC = RecordCodecBuilder.<Seshta>create(instance -> instance.group(
            Identifier.CODEC.fieldOf("subject").forGetter(Seshta::subject),
            Link.CODEC.listOf().optionalFieldOf("sequence").forGetter(seshta -> Optional.empty()),
            Codec.INT.listOf().optionalFieldOf("linking", List.of()).forGetter(Seshta::linking),
            Codec.INT.optionalFieldOf("gaps").forGetter(seshta -> Optional.of(seshta.gaps())),
            Tier.CODEC.fieldOf("tier").forGetter(Seshta::tier),
            Identifier.CODEC.fieldOf("fact").forGetter(Seshta::fact)
    ).apply(instance, (subject, sequence, linking, gaps, tier, fact) ->
            new Seshta(subject, List.of(), linking,
                    gaps.orElseGet(() -> sequence.map(seq -> defaultGaps(tier, seq)).orElse(0)),
                    tier, fact)));

    public Seshta {
        sequence = List.copyOf(sequence);
        linking = List.copyOf(linking);
    }

    /**
     * @return the sequence with multiplicities expanded, one principle per position. Empty on clients.
     */
    public List<Holder<Principle>> principles() {
        return expand(this.sequence);
    }

    /**
     * @return the principles of the links, each link repeated its multiplicity times, in order.
     */
    public static List<Holder<Principle>> expand(List<Link> links) {
        List<Holder<Principle>> principles = new ArrayList<>();
        for (Link link : links) {
            for (int count = 0; count < link.multiplicity(); count++) {
                principles.add(link.principle());
            }
        }
        return principles;
    }

    /**
     * @return true if the principle can be the hidden principle of a gap in a seshta of the tier. T1 excludes exalted principles.
     */
    public static boolean isEligible(Tier tier, Holder<Principle> principle) {
        return switch (tier) {
            case T1 -> principle.value().grade() != Principle.Grade.EXALTED;
            case T2, T3 -> true;
        };
    }

    /**
     * The gap count of a seshta without an explicit one: every eligible position of the sequence, but the tier's anchors, which stay visible.
     * At least one gap, so a sequence with fewer eligible positions than anchors still has a gap, see {@link #validate}.
     *
     * @return the default number of gaps.
     */
    public static int defaultGaps(Tier tier, List<Link> sequence) {
        long eligible = expand(sequence).stream().filter(principle -> isEligible(tier, principle)).count();
        return (int) Math.max(1, eligible - tier.anchors());
    }

    /**
     * A seshta with the default gap count of its tier, see {@link #defaultGaps}.
     */
    public static Seshta withDefaultGaps(Identifier subject, List<Link> sequence, List<Integer> linking, Tier tier, Identifier fact) {
        return new Seshta(subject, sequence, linking, defaultGaps(tier, sequence), tier, fact);
    }

    /**
     * Rejects seshta that cannot be played: no sequence, linking indices outside the sequence, fewer than one gap, or more gaps than eligible
     * positions.
     */
    public static DataResult<Seshta> validate(Seshta seshta) {
        List<Holder<Principle>> principles = seshta.principles();
        if (principles.isEmpty()) {
            return DataResult.error(() -> "Seshta sequence is empty");
        }
        for (int index : seshta.linking()) {
            if (index < 0 || index >= principles.size()) {
                return DataResult.error(() -> "Linking index " + index + " is outside the sequence of " + principles.size());
            }
        }
        long eligible = principles.stream().filter(principle -> isEligible(seshta.tier(), principle)).count();
        if (seshta.gaps() < 1) {
            return DataResult.error(() -> "Seshta needs at least one gap, has " + seshta.gaps());
        }
        if (seshta.gaps() > eligible) {
            return DataResult.error(() -> "Seshta needs " + seshta.gaps() + " gaps but has only " + eligible + " eligible positions");
        }
        return DataResult.success(seshta);
    }
}
