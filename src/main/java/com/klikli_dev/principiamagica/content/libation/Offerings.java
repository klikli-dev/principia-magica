// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

import com.klikli_dev.principiamagica.content.chain.Offering;
import com.klikli_dev.principiamagica.registry.DataMapTypeRegistry;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.Optional;

/**
 * Looks up what items dissolve into, through the {@code principiamagica:offerings} data map.
 */
public final class Offerings {

    private Offerings() {
    }

    /**
     * @return the offering of the item, or empty if the item is profane (has no entry in the data map).
     */
    public static Optional<Offering> get(Item item) {
        return Optional.ofNullable(item.builtInRegistryHolder().getData(DataMapTypeRegistry.OFFERINGS));
    }

    /**
     * @return the offering of the stack's item, or empty if the item is profane.
     */
    public static Optional<Offering> get(ItemStack stack) {
        return get(stack.getItem());
    }
}
