// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic;

import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.PrincipiaMagicaRegistries;
import com.mojang.serialization.Codec;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * The codec of relic payloads and the access to the payload of a stack. A payload is saved as its type's id and the type's own fields,
 * so the codec dispatches on the registered {@link RelicPayloadType}, like the golem job and the principle registries.
 */
public final class RelicPayloads {

    /**
     * Dispatches on the registered type of the payload: the type's id is written, then the fields of the payload.
     */
    public static final Codec<RelicPayload> CODEC = PrincipiaMagicaRegistries.RELIC_PAYLOAD_TYPE.byNameCodec()
            .dispatch(RelicPayload::type, type -> type.codec());

    private RelicPayloads() {
    }

    /**
     * @return the payload of the stack, empty if the stack is not an encrusted relic with a payload.
     */
    public static Optional<RelicPayload> of(ItemStack stack) {
        return Optional.ofNullable(stack.get(DataComponentRegistry.RELIC_PAYLOAD.get()));
    }
}
