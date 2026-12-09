// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.seshta;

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
 * The state of a seshta papyrus, stored in the {@code principiamagica:seshta_papyrus} data component. Immutable: the with-methods return a copy.
 * <p>
 * A papyrus is bound to its seed, which decided its gaps. Each gap keeps the candidates the player ruled out and, once filled, its principle.
 * The probes are one table for the whole papyrus, in the order they were made: each probe is a row with its source (the item, or the chain of
 * a poured libation), the gap it was made on, and the mark it gave for that gap. A probe never records the principle of a gap, only the
 * mark. Only filled gaps store their principle, since they are revealed.
 *
 * @param seshta the id of the seshta in the {@code principiamagica:seshta} registry.
 * @param seed   the seed the gaps were picked with, see {@link SeshtaGaps#seedFor}.
 * @param gaps   one entry per gap, in position order.
 * @param probes the probe table, oldest first.
 * @param solved true once every gap is filled. Derived from the gaps.
 */
public record SeshtaPapyrusData(Identifier seshta, long seed, List<Gap> gaps, List<Probe> probes, boolean solved) {

    public static final Codec<SeshtaPapyrusData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("seshta").forGetter(SeshtaPapyrusData::seshta),
            Codec.LONG.fieldOf("seed").forGetter(SeshtaPapyrusData::seed),
            Gap.CODEC.listOf().fieldOf("gaps").forGetter(SeshtaPapyrusData::gaps),
            Probe.CODEC.listOf().optionalFieldOf("probes", List.of()).forGetter(SeshtaPapyrusData::probes),
            Codec.BOOL.optionalFieldOf("solved", false).forGetter(SeshtaPapyrusData::solved)
    ).apply(instance, SeshtaPapyrusData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, SeshtaPapyrusData> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC.cast(), SeshtaPapyrusData::seshta,
            ByteBufCodecs.VAR_LONG, SeshtaPapyrusData::seed,
            Gap.STREAM_CODEC.apply(ByteBufCodecs.list()), SeshtaPapyrusData::gaps,
            Probe.STREAM_CODEC.apply(ByteBufCodecs.list()), SeshtaPapyrusData::probes,
            ByteBufCodecs.BOOL, SeshtaPapyrusData::solved,
            SeshtaPapyrusData::new
    );

    /**
     * What the player learnt about one gap.
     *
     * @param position   the position of the gap in the expanded sequence of the seshta.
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

    public SeshtaPapyrusData {
        gaps = List.copyOf(gaps);
        probes = List.copyOf(probes);
        solved = gaps.stream().allMatch(Gap::isFilled);
    }

    /**
     * @return a papyrus for a seshta, with its gaps at the positions, nothing filled and no probes.
     */
    public static SeshtaPapyrusData fresh(Identifier seshta, long seed, List<Integer> positions) {
        List<Gap> gaps = new ArrayList<>(positions.size());
        for (int position : positions) {
            gaps.add(new Gap(position, Optional.empty(), List.of()));
        }
        return new SeshtaPapyrusData(seshta, seed, gaps, List.of(), false);
    }

    /**
     * @return the gap at the position, if the position is a gap of the papyrus.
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
     * @return the probes made on the gap, newest first. The probe table keeps every probe; the desk refuses a repeat of the same
     *         principles on the same gap, so each set of principles appears once per gap.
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
     * @return the papyrus with a probe appended to the table, made on the gap with the mark.
     */
    public SeshtaPapyrusData withProbe(Either<Identifier, Chain> source, int position, Mark mark) {
        List<Probe> next = new ArrayList<>(this.probes);
        next.add(new Probe(source, position, mark));
        return new SeshtaPapyrusData(this.seshta, this.seed, this.gaps, next, this.solved);
    }

    /**
     * @return the papyrus with the gap filled with the principle. Filling a gap twice changes nothing.
     */
    public SeshtaPapyrusData withFilled(int position, Holder<Principle> principle) {
        return this.mapGap(position, gap -> {
            if (gap.isFilled()) {
                return gap;
            }
            return new Gap(gap.position(), Optional.of(principle), gap.crossedOut());
        });
    }

    /**
     * @return the papyrus with the principle crossed out as a candidate of the gap, or with the crossing out undone.
     */
    public SeshtaPapyrusData withCandidate(int position, Identifier principle, boolean crossedOut) {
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

    private SeshtaPapyrusData mapGap(int position, UnaryOperator<Gap> mapper) {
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
        return changed ? new SeshtaPapyrusData(this.seshta, this.seed, mapped, this.probes, this.solved) : this;
    }
}
