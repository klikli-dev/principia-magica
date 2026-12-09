// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic.payload;

import com.klikli_dev.principiamagica.content.archaeology.relic.RelicFind;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayload;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayloadType;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusData;
import com.klikli_dev.principiamagica.content.research.seshta.SeshtaPapyrusItem;
import com.klikli_dev.principiamagica.registry.RelicPayloadTypeRegistry;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * A weathered seshta tablet: a seshta papyrus for an unsolved seshta the player took up, with some of its gaps already filled. It is the
 * {@link SeshtaPapyrusItem} of the player's own gaps, so it is bound to the player, and it is solved at the desk like any papyrus.
 * <p>
 * The tablet is pre-filled only: its halves are not combinable. A seshta with two or more gaps gives a tablet with a third of them filled,
 * at least one, chosen by the random source of the find, so a gap is always left open.
 *
 * @param data the papyrus with the filled gaps, see {@link SeshtaPapyrusData}.
 */
public record WeatheredSeshta(SeshtaPapyrusData data) implements RelicPayload {

    public static final MapCodec<WeatheredSeshta> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            SeshtaPapyrusData.CODEC.fieldOf("papyrus").forGetter(WeatheredSeshta::data)
    ).apply(instance, WeatheredSeshta::new));

    /**
     * The weight of the type among the types of a find, before the breadth of the readings scales it.
     */
    public static final double TYPE_WEIGHT = 1.0;

    @Override
    public RelicPayloadType<?> type() {
        return RelicPayloadTypeRegistry.WEATHERED_SESHTA.get();
    }

    @Override
    public ItemStack unwrap() {
        return SeshtaPapyrusItem.create(this.data, Component.translatable("item.principiamagica.weathered_seshta_tablet"));
    }

    /**
     * One candidate per open seshta with two or more gaps. A seshta with more open gaps is more likely to weather into a tablet.
     */
    public static RelicPayloadType.Pool pool(RelicFind find) {
        List<RelicPayloadType.Candidate> candidates = new ArrayList<>();
        for (RelicFind.OpenSeshta open : find.openSeshtas()) {
            if (open.gaps().size() < 2) {
                continue;
            }
            candidates.add(new RelicPayloadType.Candidate(open.gaps().size(), random -> new WeatheredSeshta(weather(open, random))));
        }
        return candidates.isEmpty() ? RelicPayloadType.Pool.EMPTY : new RelicPayloadType.Pool(TYPE_WEIGHT * find.breadthScale(), candidates);
    }

    /**
     * The papyrus of the open seshta with a third of its gaps filled with their true principles, at least one. The gaps are chosen by the random
     * source, and at least one gap stays open.
     */
    static SeshtaPapyrusData weather(RelicFind.OpenSeshta open, RandomSource random) {
        List<Integer> remaining = new ArrayList<>(open.gaps());
        int filled = Math.max(1, open.gaps().size() / 3);
        SeshtaPapyrusData data = open.fresh();
        for (int pick = 0; pick < filled; pick++) {
            int position = remaining.remove(random.nextInt(remaining.size()));
            Holder<Principle> principle = open.principles().get(position);
            data = data.withFilled(position, principle);
        }
        return data;
    }
}
