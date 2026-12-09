// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic.payload;

import com.klikli_dev.principiamagica.content.archaeology.relic.RelicFind;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayload;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayloadType;
import com.klikli_dev.principiamagica.content.archaeology.relic.ostracon.LexiconOstraconItem;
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
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * An inscribed ostracon for the readings: it records the chain of one item when it is read in the hand. The payload is the item, and reading it
 * records the item with its equivalents, see {@code Readings#read}.
 * <p>
 * Only chains the player does not know yet are candidates. A candidate weighs 1, plus the mark its chain gives the open gaps of the player's
 * decrees, so a chain that fits the gaps the player is missing is more likely.
 *
 * @param item the id of the item whose chain the ostracon records.
 */
public record LexiconOstracon(Identifier item) implements RelicPayload {

    public static final MapCodec<LexiconOstracon> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.fieldOf("item").forGetter(LexiconOstracon::item)
    ).apply(instance, LexiconOstracon::new));

    /**
     * The weight of the type among the types of a find.
     */
    public static final double TYPE_WEIGHT = 2.0;

    @Override
    public RelicPayloadType<?> type() {
        return RelicPayloadTypeRegistry.LEXICON_OSTRACON.get();
    }

    @Override
    public ItemStack unwrap() {
        return LexiconOstraconItem.create(this.item);
    }

    /**
     * One candidate per unknown chain: the first item of the chain in registry order. Known chains are left out. A candidate weighs 1, plus
     * its mark on the open gaps, times the focus of the location.
     */
    public static RelicPayloadType.Pool pool(RelicFind find) {
        Map<Chain, Identifier> unknown = new LinkedHashMap<>();
        for (Item item : BuiltInRegistries.ITEM) {
            Offerings.get(item).map(Offering::chain).ifPresent(chain -> {
                if (!find.knownChains().contains(chain)) {
                    unknown.putIfAbsent(chain, BuiltInRegistries.ITEM.getKey(item));
                }
            });
        }

        List<RelicPayloadType.Candidate> candidates = new ArrayList<>(unknown.size());
        for (var entry : unknown.entrySet()) {
            Identifier item = entry.getValue();
            List<Holder<Principle>> principles = Decree.expand(entry.getKey().links());
            double weight = (1.0 + find.relevance(principles)) * find.profile().focusScale(principles);
            candidates.add(new RelicPayloadType.Candidate(weight, random -> new LexiconOstracon(item)));
        }
        return candidates.isEmpty() ? RelicPayloadType.Pool.EMPTY : new RelicPayloadType.Pool(TYPE_WEIGHT, candidates);
    }

    /**
     * The last resort of a find, when no type has a candidate: an ostracon of a random offering item, known or not. Empty only if no item
     * has an offering, so a world with no chains gives no relic.
     */
    public static Optional<RelicPayload> fallback(RandomSource random) {
        List<Identifier> items = new ArrayList<>();
        for (Item item : BuiltInRegistries.ITEM) {
            if (Offerings.get(item).isPresent()) {
                items.add(BuiltInRegistries.ITEM.getKey(item));
            }
        }
        if (items.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(new LexiconOstracon(items.get(random.nextInt(items.size()))));
    }
}
