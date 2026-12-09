// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.seshta.SequenceFit;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.Holder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.List;
import java.util.Optional;

/**
 * What the Scribe's Desk menu shows that the client cannot work out itself. The seshta sequence is hidden from clients, so the server
 * sends the principles it may show, and which of the player's readings fit and where.
 *
 * @param length   the length of the seshta sequence, in expanded positions.
 * @param revealed one entry per position: the principle if it is known or filled, empty for an unfilled gap.
 * @param fitting  the unspent readings of the player that fit the seshta and fill at least one open gap.
 */
public record DeskView(int length, List<Optional<Holder<Principle>>> revealed, List<Fitting> fitting) {

    /**
     * A reading of the player that fits the seshta somewhere. A click fills one of its placements, only the one covering the selected gap,
     * see {@link SequenceFit#choose}.
     *
     * @param chain      the reading.
     * @param placements the open gaps of each place the reading fits, in offset order, each sorted.
     */
    public record Fitting(Chain chain, List<List<Integer>> placements) {

        public static final StreamCodec<RegistryFriendlyByteBuf, Fitting> STREAM_CODEC = StreamCodec.composite(
                Chain.STREAM_CODEC, Fitting::chain,
                ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()).apply(ByteBufCodecs.list()), Fitting::placements,
                Fitting::new
        );

        public Fitting {
            placements = placements.stream().map(List::copyOf).toList();
        }

        /**
         * @return true if a placement of the reading covers the gap, so a click on the selected gap may fill it.
         */
        public boolean fillsAt(int gap) {
            for (List<Integer> placement : this.placements) {
                if (placement.contains(gap)) {
                    return true;
                }
            }
            return false;
        }

        /**
         * @return the gaps the click fills: those of the placement that covers the preferred gap, empty if none does.
         */
        public List<Integer> filledBy(int preferredGap) {
            int index = SequenceFit.choose(this.placements, preferredGap);
            return index < 0 ? List.of() : this.placements.get(index);
        }
    }

    public static final DeskView EMPTY = new DeskView(0, List.of(), List.of());

    public static final StreamCodec<RegistryFriendlyByteBuf, DeskView> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, DeskView::length,
            ByteBufCodecs.optional(ByteBufCodecs.holderRegistry(PrincipiaMagicaRegistries.Keys.PRINCIPLE)).apply(ByteBufCodecs.list()), DeskView::revealed,
            Fitting.STREAM_CODEC.apply(ByteBufCodecs.list()), DeskView::fitting,
            DeskView::new
    );

    public DeskView {
        revealed = List.copyOf(revealed);
        fitting = List.copyOf(fitting);
    }
}
