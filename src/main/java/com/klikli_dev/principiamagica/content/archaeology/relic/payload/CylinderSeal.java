// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic.payload;

import com.klikli_dev.principiamagica.content.archaeology.relic.FindProfile;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicFind;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayload;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayloadType;
import com.klikli_dev.principiamagica.content.archaeology.seal.Attunement;
import com.klikli_dev.principiamagica.content.archaeology.seal.CylinderSealItem;
import com.klikli_dev.principiamagica.registry.RelicPayloadTypeRegistry;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * A cylinder seal, found in the field: a seal attuned to one family or polarity, see {@link Attunement}. It is revealed at full charges. The
 * seal is a probe of the note at the Scribe's Desk, so its candidates are the six attunements, and its weight is the value of the attunement
 * to the player's open decrees.
 *
 * @param attunement the family or polarity the seal is attuned to.
 */
public record CylinderSeal(Attunement attunement) implements RelicPayload {

    public static final MapCodec<CylinderSeal> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Attunement.CODEC.fieldOf("attunement").forGetter(CylinderSeal::attunement)
    ).apply(instance, CylinderSeal::new));

    /**
     * The weight of the type among the types of a find. A seal is rarer than an ostracon: a seal is a whole probe of the note, so it is the
     * find to wait for. The site profiles raise it where the seals belong, see {@link FindProfile#typeWeights}.
     */
    public static final double TYPE_WEIGHT = 0.5;

    @Override
    public RelicPayloadType<?> type() {
        return RelicPayloadTypeRegistry.CYLINDER_SEAL.get();
    }

    @Override
    public ItemStack unwrap() {
        return CylinderSealItem.create(this.attunement);
    }

    /**
     * One candidate per attunement, and none if no open decree has a gap: a seal probes gaps, so it is worth nothing without one. A family
     * that the profile's focus names weighs up to {@code 1 + focusBoost} times as much as the others. Polarities are not in the focus, so they
     * keep their weight.
     */
    public static RelicPayloadType.Pool pool(RelicFind find) {
        boolean anyGap = find.openDecrees().stream().anyMatch(open -> !open.gaps().isEmpty());
        if (!anyGap) {
            return RelicPayloadType.Pool.EMPTY;
        }

        FindProfile profile = find.profile();
        List<RelicPayloadType.Candidate> candidates = new ArrayList<>();
        for (Attunement attunement : Attunement.values()) {
            double weight = 1.0;
            if (attunement.family().isPresent() && profile.focus().contains(attunement.family().get())) {
                weight *= 1.0 + profile.focusBoost();
            }
            candidates.add(new RelicPayloadType.Candidate(weight, random -> new CylinderSeal(attunement)));
        }
        return new RelicPayloadType.Pool(TYPE_WEIGHT, candidates);
    }
}
