// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.production;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;

import java.util.UUID;

/**
 * The items one golem carries for a production, as the production's record keeps them. The golem's own load is the same items: the record is what
 * is saved for the golem that is not loaded, see {@link Production#carried}.
 *
 * @param golem the golem that carries the items
 * @param item  the item with its components, a stack of one
 * @param count how many, from 1 to {@link ProductionLimits#MAX_COUNT}
 */
public record Carry(UUID golem, ItemStack item, int count) {

    public static final Codec<Carry> CODEC = RecordCodecBuilder.<Carry>create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("golem").forGetter(Carry::golem),
            ItemStack.CODEC.fieldOf("item").forGetter(Carry::item),
            Codec.intRange(1, ProductionLimits.MAX_COUNT).fieldOf("count").forGetter(Carry::count)
    ).apply(instance, Carry::new));

    public Carry {
        item = item == null || item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1);
    }
}
