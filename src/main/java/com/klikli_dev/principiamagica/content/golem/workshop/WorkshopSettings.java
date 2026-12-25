// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.LenientLists;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The settings of a workshop, set from its board.
 *
 * @param delivery      the linked container orders deliver to, see {@link Order#target()}; empty for the place the storage rules choose
 * @param ordersFirst   whether golems take orders before the stock targets of the containers
 * @param favourites    the items the player pinned on the order screen, one-item stacks with their components, in the order they were pinned
 * @param pickup        the linked container the complete delivery records of the workshop empty into, see {@link DeliveryRecords}; empty for the
 *                      delivery place, and the records wait for pickup where they are if the workshop has none
 */
public record WorkshopSettings(Optional<BlockPos> delivery, boolean ordersFirst, List<ItemStack> favourites, Optional<BlockPos> pickup) {

    /**
     * The most favourites a workshop keeps. Bounds the saved form.
     */
    public static final int MAX_FAVOURITES = 64;

    public static final WorkshopSettings DEFAULT = new WorkshopSettings(Optional.empty(), true, List.of(), Optional.empty());

    /**
     * A favourite is saved with its components, so two results of one item with different components are two favourites.
     */
    public static final Codec<WorkshopSettings> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.optionalFieldOf("delivery").forGetter(WorkshopSettings::delivery),
            Codec.BOOL.optionalFieldOf("orders_first", true).forGetter(WorkshopSettings::ordersFirst),
            LenientLists.of(ItemStack.CODEC, "favourite")
                    .validate(items -> items.size() > MAX_FAVOURITES
                            ? DataResult.error(() -> "Too many favourites")
                            : DataResult.success(items))
                    .optionalFieldOf("favourites", List.of()).forGetter(WorkshopSettings::favourites),
            BlockPos.CODEC.optionalFieldOf("pickup").forGetter(WorkshopSettings::pickup)
    ).apply(instance, WorkshopSettings::new));

    /**
     * The settings before the pickup chest existed: none is set.
     */
    public WorkshopSettings(Optional<BlockPos> delivery, boolean ordersFirst, List<ItemStack> favourites) {
        this(delivery, ordersFirst, favourites, Optional.empty());
    }

    public WorkshopSettings {
        delivery = delivery == null ? Optional.empty() : delivery;
        favourites = List.copyOf(favourites == null ? List.of() : favourites);
        pickup = pickup == null ? Optional.empty() : pickup;
    }

    /**
     * Two settings are equal when their delivery and priority are equal, and their favourites are the same items with the same components, in the
     * same order. A stack's own equality is not used: it compares the stack's identity, not its item and components.
     */
    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof WorkshopSettings that)) {
            return false;
        }
        if (this.ordersFirst != that.ordersFirst || !this.delivery.equals(that.delivery) || !this.pickup.equals(that.pickup)
                || this.favourites.size() != that.favourites.size()) {
            return false;
        }
        for (int i = 0; i < this.favourites.size(); i++) {
            ItemStack mine = this.favourites.get(i);
            ItemStack theirs = that.favourites.get(i);
            if (!ItemStack.isSameItemSameComponents(mine, theirs) || mine.getCount() != theirs.getCount()) {
                return false;
            }
        }
        return true;
    }

    @Override
    public int hashCode() {
        return this.delivery.hashCode() * 31 + Boolean.hashCode(this.ordersFirst) * 17 + this.favourites.size() + this.pickup.hashCode();
    }

    /**
     * @return the settings with the delivery container set, or cleared for the storage rules
     */
    public WorkshopSettings withDelivery(Optional<BlockPos> newDelivery) {
        return new WorkshopSettings(newDelivery, this.ordersFirst, this.favourites, this.pickup);
    }

    /**
     * @return the settings with the pickup container set, or cleared for the delivery place
     */
    public WorkshopSettings withPickup(Optional<BlockPos> newPickup) {
        return new WorkshopSettings(this.delivery, this.ordersFirst, this.favourites, newPickup);
    }

    /**
     * @return the settings with the priority of orders set
     */
    public WorkshopSettings withOrdersFirst(boolean newOrdersFirst) {
        return new WorkshopSettings(this.delivery, newOrdersFirst, this.favourites, this.pickup);
    }

    /**
     * @return the settings with the item pinned or unpinned. The item is compared with its components, and kept as a stack of one. A new favourite
     * goes last; the list is never longer than {@link #MAX_FAVOURITES}.
     */
    public WorkshopSettings withFavourite(ItemStack item, boolean favourite) {
        ItemStack kind = item.copyWithCount(1);
        List<ItemStack> updated = new ArrayList<>(this.favourites);
        updated.removeIf(known -> ItemStack.isSameItemSameComponents(known, kind));
        if (favourite && updated.size() < MAX_FAVOURITES) {
            updated.add(kind);
        }
        return new WorkshopSettings(this.delivery, this.ordersFirst, updated, this.pickup);
    }

    /**
     * @return whether the item, with its components, is a favourite of the workshop
     */
    public boolean isFavourite(ItemStack item) {
        return this.favourites.stream().anyMatch(known -> ItemStack.isSameItemSameComponents(known, item.copyWithCount(1)));
    }
}
