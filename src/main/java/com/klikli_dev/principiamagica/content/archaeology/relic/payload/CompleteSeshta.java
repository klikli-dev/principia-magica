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
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * A complete seshta tablet: a seshta papyrus with every gap filled, so it is solved. Reading it in the hand grants the seshta's fact through
 * {@code SeshtaProgression#read}, the same as a papyrus solved at the desk. The rare jackpot of the finds.
 * <p>
 * The candidates are the open seshta: a seshta the player took up and has not solved. The weight of the type is small and grows with the
 * breadth of the readings, see {@link RelicFind#breadthScale}.
 *
 * @param data the solved papyrus.
 */
public record CompleteSeshta(SeshtaPapyrusData data) implements RelicPayload {

    public static final MapCodec<CompleteSeshta> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            SeshtaPapyrusData.CODEC.fieldOf("papyrus").forGetter(CompleteSeshta::data)
    ).apply(instance, CompleteSeshta::new));

    /**
     * The weight of the type among the types of a find, before the breadth of the readings scales it. Rare by design.
     */
    public static final double TYPE_WEIGHT = 0.25;

    @Override
    public RelicPayloadType<?> type() {
        return RelicPayloadTypeRegistry.COMPLETE_SESHTA.get();
    }

    @Override
    public ItemStack unwrap() {
        return SeshtaPapyrusItem.create(this.data, Component.translatable("item.principiamagica.complete_seshta_tablet"));
    }

    /**
     * One candidate per open seshta, each equally likely.
     */
    public static RelicPayloadType.Pool pool(RelicFind find) {
        List<RelicPayloadType.Candidate> candidates = new ArrayList<>();
        for (RelicFind.OpenSeshta open : find.openSeshtas()) {
            candidates.add(new RelicPayloadType.Candidate(1.0, random -> new CompleteSeshta(solve(open))));
        }
        return candidates.isEmpty() ? RelicPayloadType.Pool.EMPTY : new RelicPayloadType.Pool(TYPE_WEIGHT * find.breadthScale(), candidates);
    }

    /**
     * The papyrus of the open seshta with every gap filled with its true principle.
     */
    static SeshtaPapyrusData solve(RelicFind.OpenSeshta open) {
        SeshtaPapyrusData data = open.fresh();
        for (int position : open.gaps()) {
            Holder<Principle> principle = open.principles().get(position);
            data = data.withFilled(position, principle);
        }
        return data;
    }
}
