// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic;

import com.klikli_dev.modonomicon.research.ResearchServices;
import com.klikli_dev.modonomicon.research.state.ResearchStateManager;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.readings.Readings;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.decree.Decree;
import com.klikli_dev.principiamagica.content.research.decree.DecreeGaps;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteData;
import com.klikli_dev.principiamagica.content.research.decree.Mark;
import com.klikli_dev.principiamagica.content.research.decree.Marks;
import com.klikli_dev.principiamagica.content.research.decree.SequenceFit;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What a find knows about the excavating player, read once when the find is rolled. The payload types weigh their candidates from it, so
 * a payload type never reads the player itself.
 * <p>
 * The state is read on the server: the readings, the research facts, and the decrees, whose sequences are hidden from clients. Every player
 * finds relics, new ones included: a fresh player has no decrees and no chains, so only the teaching ostraca and the formula ostraca have
 * candidates, see {@link RelicFinds}. A solved decree is closed, so it carries no weight.
 *
 * @param readItems   the item ids the player has read, see {@link Readings#data}.
 * @param knownChains the chains the player knows, see {@link Readings#knownChains}.
 * @param openDecrees the decrees the player took up and has not solved yet, see {@link OpenDecree}.
 * @param profile     the profile of the location the find is rolled at. The payload types weigh their chains by its focus.
 */
public record RelicFind(Set<Identifier> readItems, Set<Chain> knownChains, List<OpenDecree> openDecrees, FindProfile profile) {

    /**
     * The fact that unlocks the Encrusted Relics entry of the book. The entry hangs from the Drying Slab entry, so the book requires the fact
     * that the Drying Slab entry was viewed once. The book generates that fact from the entry's id, and it is granted when a player first
     * finds a relic, see {@link #discover}, so a newcomer can learn what the relic is without the book's earlier entries.
     */
    public static final Identifier DRYING_SLAB_VIEWED_FACT = Identifier.fromNamespaceAndPath(PrincipiaMagica.MODID,
            "generated/principia/facts/entry_viewed_once/libation_drying_slab");

    /**
     * The number of known chains at which the breadth of the readings reaches its full effect on the decree tablets.
     */
    public static final int BREADTH_FULL = 20;

    /**
     * An unsolved decree the player took up, with the gaps the player has for it.
     *
     * @param id         the id of the decree.
     * @param decree     the decree, with its hidden sequence. Only the server has it.
     * @param seed       the seed of the player's gaps, see {@link DecreeGaps#seedFor}.
     * @param principles the expanded sequence of the decree.
     * @param gaps       the positions of the player's gaps. Nothing is filled yet.
     */
    public record OpenDecree(Identifier id, Decree decree, long seed, List<Holder<Principle>> principles, List<Integer> gaps) {

        /**
         * @return a note of the decree for the player, with its gaps and nothing filled.
         */
        public DecreeNoteData fresh() {
            return DecreeNoteData.fresh(this.id, this.seed, this.gaps);
        }
    }

    /**
     * Tells the player that a relic is found: grants {@link #DRYING_SLAB_VIEWED_FACT}, which unlocks the Encrusted Relics entry, and syncs
     * the research state. Does nothing if the player already has the fact.
     */
    public static void discover(ServerPlayer player) {
        ResearchStateManager manager = ResearchStateManager.get();
        if (manager.getStateFor(player).hasFact(DRYING_SLAB_VIEWED_FACT)) {
            return;
        }
        ResearchServices.hooks().applyStateChange(player, () -> manager.grantFact(player, DRYING_SLAB_VIEWED_FACT));
        manager.syncFor(player);
    }

    /**
     * @return the find context of the player at the default profile, see {@link #of(ServerPlayer, FindProfile)}.
     */
    public static RelicFind of(ServerPlayer player) {
        return of(player, FindProfile.DEFAULT);
    }

    /**
     * @return the find context of the player at the profile. Every player has one, a fresh player just has no open decrees.
     */
    public static RelicFind of(ServerPlayer player, FindProfile profile) {
        var state = ResearchStateManager.get().getStateFor(player);
        List<OpenDecree> open = new ArrayList<>();
        for (var holder : player.level().registryAccess().lookupOrThrow(PrincipiaMagicaRegistries.Keys.DECREE).listElements().toList()) {
            Decree decree = holder.value();
            // A solved decree is closed: its note and its tablets are worth nothing more.
            if (state.hasFact(decree.fact())) {
                continue;
            }
            // Only the decrees the player took up count as open, see the note stage of the book.
            if (!state.hasFact(noteFactOf(decree.fact()))) {
                continue;
            }
            Identifier id = holder.key().identifier();
            long seed = DecreeGaps.seedFor(player.getUUID(), id);
            open.add(new OpenDecree(id, decree, seed, decree.principles(), DecreeGaps.positions(decree, seed)));
        }
        return new RelicFind(Set.copyOf(Readings.data(player).readItems()), Readings.knownChains(player), open, profile);
    }

    /**
     * @return the note fact of a decree fact: the fact with the suffix {@code _note}, as the datagen names it.
     */
    public static Identifier noteFactOf(Identifier decreeFact) {
        return Identifier.fromNamespaceAndPath(decreeFact.getNamespace(), decreeFact.getPath() + "_note");
    }

    /**
     * @return how much the breadth of the readings scales the weight of the decree tablets: from 1, up to 2 at {@link #BREADTH_FULL} known chains.
     */
    public double breadthScale() {
        return 1.0 + Math.min(this.knownChains.size(), BREADTH_FULL) / (double) BREADTH_FULL;
    }

    /**
     * @return the strongest mark weight the chain has on any open gap of any open decree, see {@link #markWeight}. Zero if no open gap is
     * related to the chain.
     */
    public int relevance(List<Holder<Principle>> chain) {
        int best = 0;
        for (OpenDecree open : this.openDecrees) {
            for (int position : open.gaps()) {
                best = Math.max(best, markWeight(Marks.best(chain, open.principles().get(position))));
            }
        }
        return best;
    }

    /**
     * @return true if the chain fits one of the open decrees: it lies over the gaps of the decree and covers at least one of them.
     */
    public boolean fitsAnyOpenGap(List<Holder<Principle>> chain) {
        for (OpenDecree open : this.openDecrees) {
            if (!SequenceFit.fits(chain, open.principles(), new HashSet<>(open.gaps())).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    /**
     * How strongly a mark weighs toward an open gap: exact is the most useful, none does not count.
     */
    public static int markWeight(Mark mark) {
        return switch (mark) {
            case EXACT -> 4;
            case TWIN -> 3;
            case KIN -> 2;
            case NONE -> 0;
        };
    }
}
