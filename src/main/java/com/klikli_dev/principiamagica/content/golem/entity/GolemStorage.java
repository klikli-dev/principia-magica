// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.entity;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The items a golem carries, kept on a golem item so they survive stylus pickup.
 *
 * @param hand  the hand item: the tool while working, or the carried item
 * @param back  the back item: the tool while the golem carries something
 * @param extra the extra carry stacks of a Sap-widened job, see {@link GolemEntity#getExtraCarry}
 */
public record GolemStorage(ItemStack hand, ItemStack back, List<ItemStack> extra) {

    public static final Codec<GolemStorage> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.OPTIONAL_CODEC.fieldOf("hand").forGetter(GolemStorage::hand),
            ItemStack.OPTIONAL_CODEC.fieldOf("back").forGetter(GolemStorage::back),
            ItemStack.OPTIONAL_CODEC.listOf().optionalFieldOf("extra", List.of()).forGetter(GolemStorage::extra)
    ).apply(instance, GolemStorage::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, GolemStorage> STREAM_CODEC = StreamCodec.composite(
            ItemStack.OPTIONAL_STREAM_CODEC, GolemStorage::hand,
            ItemStack.OPTIONAL_STREAM_CODEC, GolemStorage::back,
            ByteBufCodecs.collection(ArrayList::new, ItemStack.OPTIONAL_STREAM_CODEC), GolemStorage::extra,
            GolemStorage::new
    );

    /**
     * @return the total number of items stored in the hand, the back and the extra stacks
     */
    public int itemCount() {
        return this.hand.getCount() + this.back.getCount() + this.extra.stream().mapToInt(ItemStack::getCount).sum();
    }

    /**
     * Snapshots the hand, the back and the extra stacks. The golem keeps them, so the caller decides what to do with the snapshot.
     */
    public static GolemStorage capture(GolemEntity golem) {
        return new GolemStorage(golem.getHandItem().copy(), golem.getBackItem().copy(),
                golem.getExtraCarry().stream().map(ItemStack::copy).toList());
    }

    /**
     * Puts the stored items back on the golem. Used when a golem item with storage is placed.
     */
    public void restoreTo(GolemEntity golem) {
        golem.setHandItem(this.hand.copy());
        golem.setBackItem(this.back.copy());
        golem.setExtraCarry(this.extra);
    }
}
