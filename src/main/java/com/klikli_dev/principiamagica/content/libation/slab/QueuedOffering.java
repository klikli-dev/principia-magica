// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.slab;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * One entry of the queue of a {@link LibationSlabBlockEntity}: a stack of offerings and the player who put it on the slab by hand.
 * <p>
 * The owner is null for an entry fed by a hopper or a pipe. Further information about an entry belongs in this record, not in parallel
 * structures. The queue is an ordered list of these, see {@link OfferingQueue}.
 *
 * @param stack the offerings of the entry. Never empty.
 * @param owner the player who put the offerings on the slab by hand, or null.
 */
public record QueuedOffering(ItemStack stack, @Nullable UUID owner) {

    public static final Codec<QueuedOffering> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            ItemStack.CODEC.fieldOf("item").forGetter(QueuedOffering::stack),
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(entry -> Optional.ofNullable(entry.owner()))
    ).apply(instance, (stack, owner) -> new QueuedOffering(stack, owner.orElse(null))));

    public static final StreamCodec<RegistryFriendlyByteBuf, QueuedOffering> STREAM_CODEC = StreamCodec.composite(
            ItemStack.STREAM_CODEC, QueuedOffering::stack,
            ByteBufCodecs.optional(UUIDUtil.STREAM_CODEC), entry -> Optional.ofNullable(entry.owner()),
            (stack, owner) -> new QueuedOffering(stack, owner.orElse(null))
    );
}
