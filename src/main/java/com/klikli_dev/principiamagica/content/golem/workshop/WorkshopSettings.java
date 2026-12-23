// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The settings of a workshop, set from its board.
 *
 * @param delivery      the linked container orders deliver to, see {@link Order#target()}; empty for the place the storage rules choose
 * @param ordersFirst   whether golems take orders before the stock targets of the containers
 * @param favourites    the items the player pinned on the order screen, in the order they were pinned
 */
public record WorkshopSettings(Optional<BlockPos> delivery, boolean ordersFirst, List<Item> favourites) {

    /**
     * The most favourites a workshop keeps. Bounds the saved form.
     */
    public static final int MAX_FAVOURITES = 64;

    public static final WorkshopSettings DEFAULT = new WorkshopSettings(Optional.empty(), true, List.of());

    public static final Codec<WorkshopSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.optionalFieldOf("delivery").forGetter(WorkshopSettings::delivery),
            Codec.BOOL.optionalFieldOf("orders_first", true).forGetter(WorkshopSettings::ordersFirst),
            BuiltInRegistries.ITEM.byNameCodec().listOf()
                    .validate(items -> items.size() > MAX_FAVOURITES
                            ? DataResult.error(() -> "Too many favourites")
                            : DataResult.success(items))
                    .optionalFieldOf("favourites", List.of()).forGetter(WorkshopSettings::favourites)
    ).apply(instance, WorkshopSettings::new));

    public WorkshopSettings {
        delivery = delivery == null ? Optional.empty() : delivery;
        favourites = List.copyOf(favourites == null ? List.of() : favourites);
    }

    /**
     * @return the settings with the delivery container set, or cleared for the storage rules
     */
    public WorkshopSettings withDelivery(Optional<BlockPos> newDelivery) {
        return new WorkshopSettings(newDelivery, this.ordersFirst, this.favourites);
    }

    /**
     * @return the settings with the priority of orders set
     */
    public WorkshopSettings withOrdersFirst(boolean newOrdersFirst) {
        return new WorkshopSettings(this.delivery, newOrdersFirst, this.favourites);
    }

    /**
     * @return the settings with the item pinned or unpinned. A new favourite goes last; the list is never longer than {@link #MAX_FAVOURITES}.
     */
    public WorkshopSettings withFavourite(Item item, boolean favourite) {
        List<Item> updated = new ArrayList<>(this.favourites);
        updated.remove(item);
        if (favourite && updated.size() < MAX_FAVOURITES) {
            updated.add(item);
        }
        return new WorkshopSettings(this.delivery, this.ordersFirst, updated);
    }
}
