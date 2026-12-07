// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic;

import net.minecraft.world.item.ItemStack;

/**
 * The hidden content of an encrusted relic: what the relic turns into once it is dried on the Drying Slab.
 * <p>
 * The payload is rolled when the relic is excavated, when the player is known, and stored in the {@code principiamagica:relic_payload}
 * data component. Unwrapping only reads that component, so drying works with hoppers and pipes, and needs no player.
 * <p>
 * Each implementation is a record with a {@link RelicPayloadType} registered in {@code RelicPayloadTypeRegistry}. To add a payload, see the
 * package documentation of {@link RelicPayloadType}.
 */
public interface RelicPayload {

    /**
     * @return the registered type of the payload, which holds its codec and its roller.
     */
    RelicPayloadType<?> type();

    /**
     * @return the item the payload is revealed as when the relic is unwrapped. Each call makes a new stack.
     */
    ItemStack unwrap();
}
