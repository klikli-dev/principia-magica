// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic;

import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A Principia find from excavation: an encrusted relic. Its payload is hidden in the {@code principiamagica:relic_payload} component, see
 * {@link RelicPayload}, and is revealed when the relic is dried on the Drying Slab.
 * <p>
 * The tooltip tiers say only that the crust must be dried. They never show the payload.
 */
public class EncrustedRelicItem extends Item {

    public static final int STACK_SIZE = 16;

    public EncrustedRelicItem(Properties properties) {
        super(properties);
    }

    /**
     * @return an encrusted relic holding the payload.
     */
    public static ItemStack create(RelicPayload payload) {
        ItemStack stack = new ItemStack(ItemRegistry.ENCRUSTED_RELIC.get());
        stack.set(DataComponentRegistry.RELIC_PAYLOAD.get(), payload);
        return stack;
    }
}
