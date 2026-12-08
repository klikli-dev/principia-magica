// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic.payload;

import com.klikli_dev.principiamagica.content.archaeology.relic.FindProfile;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicFind;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayload;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayloadType;
import com.klikli_dev.principiamagica.content.archaeology.relic.ostracon.FormulaOstraconItem;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Offering;
import com.klikli_dev.principiamagica.content.libation.Offerings;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.decree.Decree;
import com.klikli_dev.principiamagica.registry.RelicPayloadTypeRegistry;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * An inscribed ostracon for the Scribe's Desk: a single-use carved chain. At the desk it is poured like a clay phial, see {@code DeskActions}:
 * it fills the gaps its chain fits, or probes the selected gap otherwise.
 * <p>
 * The candidates are the chains of the offering items. A chain that fits an open gap of one of the player's decrees weighs 6, a chain
 * that is only related to a gap weighs its mark, and a chain the player does not know yet counts double. Every weight is then scaled by the focus of the location, see {@link FindProfile#focusScale}.
 *
 * @param chain the chain the ostracon carries.
 */
public record FormulaOstracon(Chain chain) implements RelicPayload {

    public static final MapCodec<FormulaOstracon> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Chain.CODEC.fieldOf("chain").forGetter(FormulaOstracon::chain)
    ).apply(instance, FormulaOstracon::new));

    /**
     * The weight of the type among the types of a find.
     */
    public static final double TYPE_WEIGHT = 1.0;

    /**
     * The weight of a chain that fits an open gap.
     */
    public static final int FIT_WEIGHT = 6;

    /**
     * The weight of every chain while no open gap is related to any chain, see {@link #pool}.
     */
    public static final double BASE_WEIGHT = 1.0;

    @Override
    public RelicPayloadType<?> type() {
        return RelicPayloadTypeRegistry.FORMULA_OSTRACON.get();
    }

    @Override
    public ItemStack unwrap() {
        return FormulaOstraconItem.create(this.chain);
    }

    /**
     * One candidate per distinct offering chain. While an open gap is related to some chain, only the related chains are weighed, so a
     * player with open decrees gets the same odds as before. Otherwise, as for a fresh player with no open gap, every chain weighs
     * {@link #BASE_WEIGHT}, so the formula ostraca still turn up. Never empty while there is an offering.
     */
    public static RelicPayloadType.Pool pool(RelicFind find) {
        Set<Chain> chains = new LinkedHashSet<>();
        for (Item item : BuiltInRegistries.ITEM) {
            Offerings.get(item).map(Offering::chain).ifPresent(chains::add);
        }

        Map<Chain, Double> related = new LinkedHashMap<>();
        for (Chain chain : chains) {
            List<Holder<Principle>> principles = Decree.expand(chain.links());
            double weight = find.fitsAnyOpenGap(principles) ? FIT_WEIGHT : find.relevance(principles);
            if (weight > 0.0) {
                related.put(chain, weight);
            }
        }
        boolean anyRelated = !related.isEmpty();

        List<RelicPayloadType.Candidate> candidates = new ArrayList<>();
        for (Chain chain : chains) {
            double weight = anyRelated ? related.getOrDefault(chain, 0.0) : BASE_WEIGHT;
            if (weight <= 0.0) {
                continue;
            }
            if (!find.knownChains().contains(chain)) {
                weight *= 2.0;
            }
            weight *= find.profile().focusScale(Decree.expand(chain.links()));
            candidates.add(new RelicPayloadType.Candidate(weight, random -> new FormulaOstracon(chain)));
        }
        return candidates.isEmpty() ? RelicPayloadType.Pool.EMPTY : new RelicPayloadType.Pool(TYPE_WEIGHT, candidates);
    }
}
