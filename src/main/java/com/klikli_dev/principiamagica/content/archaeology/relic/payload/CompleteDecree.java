// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic.payload;

import com.klikli_dev.principiamagica.content.archaeology.relic.RelicFind;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayload;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayloadType;
import com.klikli_dev.principiamagica.content.principle.Principle;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteData;
import com.klikli_dev.principiamagica.content.research.decree.DecreeNoteItem;
import com.klikli_dev.principiamagica.registry.RelicPayloadTypeRegistry;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * A complete decree tablet: a decree note with every gap filled, so it is solved. Reading it in the hand grants the decree's fact through
 * {@code DecreeProgression#read}, the same as a note solved at the desk. The rare jackpot of the finds.
 * <p>
 * The candidates are the open decrees: a decree the player took up and has not solved. The weight of the type is small and grows with the
 * breadth of the readings, see {@link RelicFind#breadthScale}.
 *
 * @param data the solved note.
 */
public record CompleteDecree(DecreeNoteData data) implements RelicPayload {

    public static final MapCodec<CompleteDecree> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            DecreeNoteData.CODEC.fieldOf("note").forGetter(CompleteDecree::data)
    ).apply(instance, CompleteDecree::new));

    /**
     * The weight of the type among the types of a find, before the breadth of the readings scales it. Rare by design.
     */
    public static final double TYPE_WEIGHT = 0.25;

    @Override
    public RelicPayloadType<?> type() {
        return RelicPayloadTypeRegistry.COMPLETE_DECREE.get();
    }

    @Override
    public ItemStack unwrap() {
        return DecreeNoteItem.create(this.data);
    }

    /**
     * One candidate per open decree, each equally likely.
     */
    public static RelicPayloadType.Pool pool(RelicFind find) {
        List<RelicPayloadType.Candidate> candidates = new ArrayList<>();
        for (RelicFind.OpenDecree open : find.openDecrees()) {
            candidates.add(new RelicPayloadType.Candidate(1.0, random -> new CompleteDecree(solve(open))));
        }
        return candidates.isEmpty() ? RelicPayloadType.Pool.EMPTY : new RelicPayloadType.Pool(TYPE_WEIGHT * find.breadthScale(), candidates);
    }

    /**
     * The note of the open decree with every gap filled with its true principle.
     */
    static DecreeNoteData solve(RelicFind.OpenDecree open) {
        DecreeNoteData data = open.fresh();
        for (int position : open.gaps()) {
            Holder<Principle> principle = open.principles().get(position);
            data = data.withFilled(position, principle);
        }
        return data;
    }
}
