// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.registry;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.relic.RelicPayloadType;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.CompleteDecree;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.CylinderSeal;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.FormulaOstracon;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.TeachingOstracon;
import com.klikli_dev.principiamagica.content.archaeology.relic.payload.WeatheredDecree;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The payload types of encrusted relics, see {@link RelicPayloadType} for how to add one.
 */
public class RelicPayloadTypeRegistry {
    public static final DeferredRegister<RelicPayloadType<?>> PAYLOAD_TYPES = DeferredRegister.create(PrincipiaMagicaRegistries.Keys.RELIC_PAYLOAD_TYPE, PrincipiaMagica.MODID);

    public static final DeferredHolder<RelicPayloadType<?>, RelicPayloadType<TeachingOstracon>> TEACHING_OSTRACON = PAYLOAD_TYPES.register("teaching_ostracon",
            () -> new RelicPayloadType<>(TeachingOstracon.CODEC, TeachingOstracon::pool));

    public static final DeferredHolder<RelicPayloadType<?>, RelicPayloadType<FormulaOstracon>> FORMULA_OSTRACON = PAYLOAD_TYPES.register("formula_ostracon",
            () -> new RelicPayloadType<>(FormulaOstracon.CODEC, FormulaOstracon::pool));

    public static final DeferredHolder<RelicPayloadType<?>, RelicPayloadType<WeatheredDecree>> WEATHERED_DECREE = PAYLOAD_TYPES.register("weathered_decree",
            () -> new RelicPayloadType<>(WeatheredDecree.CODEC, WeatheredDecree::pool));

    public static final DeferredHolder<RelicPayloadType<?>, RelicPayloadType<CompleteDecree>> COMPLETE_DECREE = PAYLOAD_TYPES.register("complete_decree",
            () -> new RelicPayloadType<>(CompleteDecree.CODEC, CompleteDecree::pool));

    public static final DeferredHolder<RelicPayloadType<?>, RelicPayloadType<CylinderSeal>> CYLINDER_SEAL = PAYLOAD_TYPES.register("cylinder_seal",
            () -> new RelicPayloadType<>(CylinderSeal.CODEC, CylinderSeal::pool));
}
