// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.decree;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.mojang.datafixers.util.Either;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.UnaryOperator;

/**
 * The state of a decree note, stored in the {@code principiamagica:decree_note} data component. Immutable: the with-methods return a copy.
 * <p>
 * A note is bound to its seed, which decided its gaps. Each gap keeps the candidates the player ruled out and, once filled, its principle.
 * The probes are one table for the whole note, in the order they were made: each probe is a row with its source (the item, or the chain of
 * a poured libation), the gap it was made on, and the mark it gave for that gap. A probe never records the principle of a gap, only the
 * mark. Only filled gaps store their principle, since they are revealed.
 *
 * @param decree the id of the decree in the {@code principiamagica:decree} registry.
 * @param seed   the seed the gaps were picked with, see {@link DecreeGaps#seedFor}.
 * @param gaps   one entry per gap, in position order.
 * @param probes the probe table, oldest first.
 * @param solved true once every gap is filled. Derived from the gaps.
 */
public record DecreeNoteData(Identifier decree, long seed, List<Gap> gaps, List<Probe> probes, boolean solved) {

    public static final Codec<DecreeNoteData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("decree").forGetter(DecreeNoteData::decree),
            Codec.LONG.fieldOf("seed").forGetter(DecreeNoteData::seed),
            Gap.CODEC.listOf().fieldOf("gaps").forGetter(DecreeNoteData::gaps),
            Probe.CODEC.listOf().optionalFieldOf("probes", List.of()).forGetter(DecreeNoteData::probes),
            Codec.BOOL.optionalFieldOf("solved", false).forGetter(DecreeNoteData::solved)
    ).apply(instance, DecreeNoteData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, DecreeNoteData> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC.cast(), DecreeNoteData::decree,
            ByteBufCodecs.VAR_LONG, DecreeNoteData::seed,
            Gap.STREAM_CODEC.apply(ByteBufCodecs.list()), DecreeNoteData::gaps,
            Probe.STREAM_CODEC.apply(ByteBufCodecs.list()), DecreeNoteData::probes,
            ByteBufCodecs.BOOL, DecreeNoteData::solved,
            DecreeNoteData::new
    );

    /**
     * What the player learnt about one gap.
     *
     * @param position   the position of the gap in the expanded sequence of the decree.
     * @param filled     the principle of the gap once it is filled, empty before.
     * @param crossedOut the principles the player ruled out as candidates for this gap.
     */
    public record Gap(int position, Optional<Holder<Principle>> filled, List<Identifier> crossedOut) {

        public static final Codec<Gap> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("position").forGetter(Gap::position),
                PrincipiaMagicaRegistries.PRINCIPLE.holderByNameCodec().optionalFieldOf("filled").forGetter(Gap::filled),
                Identifier.CODEC.listOf().optionalFieldOf("crossed_out", List.of()).forGetter(Gap::crossedOut)
        ).apply(instance, Gap::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, Gap> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Gap::position,
                ByteBufCodecs.optional(ByteBufCodecs.holderRegistry(PrincipiaMagicaRegistries.Keys.PRINCIPLE)), Gap::filled,
                Identifier.STREAM_CODEC.cast().apply(ByteBufCodecs.list()), Gap::crossedOut,
                Gap::new
        );

        public Gap {
            crossedOut = List.copyOf(crossedOut);
        }

        public boolean isFilled() {
            return this.filled.isPresent();
        }
    }

    /**
     * One row of the probe table: an item that was sacrificed, or a chain that was poured, and the mark it gave for one gap. A probe is spent
     * on the gap the player selected, so a row is about exactly one gap.
     *
     * @param source   the id of the item, or the chain of the libation. Never the principle of a gap.
     * @param position the position of the gap the probe was made on.
     * @param mark     the mark the probe gave for that gap.
     */
    public record Probe(Either<Identifier, Chain> source, int position, Mark mark) {

        public static final Codec<Probe> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.either(Identifier.CODEC, Chain.CODEC).fieldOf("source").forGetter(Probe::source),
                Codec.INT.fieldOf("position").forGetter(Probe::position),
                Mark.CODEC.fieldOf("mark").forGetter(Probe::mark)
        ).apply(instance, Probe::new));

        public static final StreamCodec<RegistryFriendlyByteBuf, Probe> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.either(Identifier.STREAM_CODEC.cast(), Chain.STREAM_CODEC), Probe::source,
                ByteBufCodecs.VAR_INT, Probe::position,
                ByteBufCodecs.VAR_INT.map(index -> Mark.values()[index], Mark::ordinal), Probe::mark,
                Probe::new
        );

        /**
         * @return the mark this probe gave for the gap, empty for any other gap.
         */
        public Optional<Mark> markAt(int position) {
            return this.position == position ? Optional.of(this.mark) : Optional.empty();
        }
    }

    public DecreeNoteData {
        gaps = List.copyOf(gaps);
        probes = List.copyOf(probes);
        solved = gaps.stream().allMatch(Gap::isFilled);
    }

    /**
     * @return a note for a decree, with its gaps at the positions, nothing filled and no probes.
     */
    public static DecreeNoteData fresh(Identifier decree, long seed, List<Integer> positions) {
        List<Gap> gaps = new ArrayList<>(positions.size());
        for (int position : positions) {
            gaps.add(new Gap(position, Optional.empty(), List.of()));
        }
        return new DecreeNoteData(decree, seed, gaps, List.of(), false);
    }

    /**
     * @return the gap at the position, if the position is a gap of the note.
     */
    public Optional<Gap> gap(int position) {
        return this.gaps.stream().filter(gap -> gap.position() == position).findFirst();
    }

    /**
     * @return the positions of all gaps, filled or not.
     */
    public Set<Integer> gapPositions() {
        Set<Integer> positions = new TreeSet<>();
        for (Gap gap : this.gaps) {
            positions.add(gap.position());
        }
        return positions;
    }

    /**
     * @return the positions of the gaps that are not filled yet.
     */
    public Set<Integer> unfilledPositions() {
        Set<Integer> positions = new TreeSet<>();
        for (Gap gap : this.gaps) {
            if (!gap.isFilled()) {
                positions.add(gap.position());
            }
        }
        return positions;
    }

    /**
     * The best mark any probe gave for the gap so far.
     *
     * @return the strongest mark, empty if no probe has marked the gap.
     */
    public Optional<Mark> bestMark(int position) {
        Optional<Mark> best = Optional.empty();
        for (Probe probe : this.probes) {
            Optional<Mark> mark = probe.markAt(position);
            if (mark.isPresent() && (best.isEmpty() || mark.get().isStrongerThan(best.get()))) {
                best = mark;
            }
        }
        return best;
    }

    /**
     * @return the probes made on the gap, newest first. The probe table keeps every probe, so the same item can be sacrificed twice.
     */
    public List<Probe> probesAt(int position) {
        List<Probe> probes = new ArrayList<>();
        for (int index = this.probes.size() - 1; index >= 0; index--) {
            if (this.probes.get(index).position() == position) {
                probes.add(this.probes.get(index));
            }
        }
        return probes;
    }

    /**
     * @return the note with a probe appended to the table, made on the gap with the mark.
     */
    public DecreeNoteData withProbe(Either<Identifier, Chain> source, int position, Mark mark) {
        List<Probe> next = new ArrayList<>(this.probes);
        next.add(new Probe(source, position, mark));
        return new DecreeNoteData(this.decree, this.seed, this.gaps, next, this.solved);
    }

    /**
     * @return the note with the gap filled with the principle. Filling a gap twice changes nothing.
     */
    public DecreeNoteData withFilled(int position, Holder<Principle> principle) {
        return this.mapGap(position, gap -> {
            if (gap.isFilled()) {
                return gap;
            }
            return new Gap(gap.position(), Optional.of(principle), gap.crossedOut());
        });
    }

    /**
     * @return the note with the principle crossed out as a candidate of the gap, or with the crossing out undone.
     */
    public DecreeNoteData withCandidate(int position, Identifier principle, boolean crossedOut) {
        return this.mapGap(position, gap -> {
            List<Identifier> crossed = new ArrayList<>(gap.crossedOut());
            if (crossedOut) {
                if (!crossed.contains(principle)) {
                    crossed.add(principle);
                }
            } else {
                crossed.remove(principle);
            }
            return new Gap(gap.position(), gap.filled(), crossed);
        });
    }

    private DecreeNoteData mapGap(int position, UnaryOperator<Gap> mapper) {
        List<Gap> mapped = new ArrayList<>(this.gaps.size());
        boolean changed = false;
        for (Gap gap : this.gaps) {
            if (gap.position() == position) {
                Gap next = mapper.apply(gap);
                changed |= !next.equals(gap);
                mapped.add(next);
            } else {
                mapped.add(gap);
            }
        }
        return changed ? new DecreeNoteData(this.decree, this.seed, mapped, this.probes, this.solved) : this;
    }
}
