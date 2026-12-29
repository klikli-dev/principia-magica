// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * One ingredient the golem's next craft is short of, with the exact missing count.
 *
 * @param item   one example item of the missing ingredient (count 1), matching what the tablet shows
 * @param amount how many more items are needed for the next craft (at least 1)
 */
public record MissingItem(ItemStack item, int amount) {

    public static final StreamCodec<RegistryFriendlyByteBuf, MissingItem> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, MissingItem::item,
            ByteBufCodecs.VAR_INT, MissingItem::amount,
            MissingItem::new);

    public static final StreamCodec<RegistryFriendlyByteBuf, List<MissingItem>> LIST_STREAM_CODEC =
            STREAM_CODEC.apply(ByteBufCodecs.list());

    /**
     * Merges {@code amount} of {@code example} into {@code out}, summing counts for matching items (ignoring stack size).
     */
    public static void addTo(List<MissingItem> out, ItemStack example, int amount) {
        if (example.isEmpty() || amount <= 0) {
            return;
        }
        ItemStack single = example.copyWithCount(1);
        for (int i = 0; i < out.size(); i++) {
            MissingItem existing = out.get(i);
            if (ItemStack.isSameItemSameComponents(existing.item(), single)) {
                out.set(i, new MissingItem(existing.item(), existing.amount() + amount));
                return;
            }
        }
        out.add(new MissingItem(single, amount));
    }

    /**
     * Compares two {@link MissingItem} lists by item, components, and amount (since {@link ItemStack#equals} is identity-based).
     */
    public static boolean sameList(List<MissingItem> a, List<MissingItem> b) {
        if (a == b) {
            return true;
        }
        if (a == null || b == null || a.size() != b.size()) {
            return false;
        }
        for (int i = 0; i < a.size(); i++) {
            MissingItem first = a.get(i);
            MissingItem second = b.get(i);
            if (first.amount() != second.amount() || !ItemStack.isSameItemSameComponents(first.item(), second.item())) {
                return false;
            }
        }
        return true;
    }
}
