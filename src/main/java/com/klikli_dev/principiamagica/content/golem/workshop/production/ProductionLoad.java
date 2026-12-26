// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * The part of a golem's pouch that belongs to a production: the items the golem collects for the production's silos. A golem has a load or a craft
 * run, never both. The load is saved with the golem, next to its pouch; the record of the production keeps the same count as its {@link Carry}.
 *
 * @param order the order of the production the items are for
 * @param item  the item with its components, a stack of one
 * @param count how many items the pouch holds for the production, from 1 to {@link ProductionLimits#MAX_COUNT}
 */
public record ProductionLoad(UUID order, ItemStack item, int count) {

    public static final Codec<ProductionLoad> CODEC = RecordCodecBuilder.<ProductionLoad>create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("order").forGetter(ProductionLoad::order),
            ItemStack.CODEC.fieldOf("item").forGetter(ProductionLoad::item),
            Codec.intRange(1, ProductionLimits.MAX_COUNT).fieldOf("count").forGetter(ProductionLoad::count)
    ).apply(instance, ProductionLoad::new)).validate(
            load -> load.item().isEmpty() ? DataResult.error(() -> "A load names no item") : DataResult.success(load));

    public ProductionLoad {
        item = item == null || item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1);
    }
}
