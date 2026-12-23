// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workplace.shared;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.codec.StreamCodec;

import java.util.UUID;

/**
 * A golem's membership in a shared storage, carried by a golem item when the golem is picked up.
 *
 * @param storage the id of the shared storage
 * @param member  the entity id the golem was listed under as a member, the id of the golem that was picked up
 */
public record SharedMembership(UUID storage, UUID member) {

    public static final Codec<SharedMembership> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            UUIDUtil.CODEC.fieldOf("storage").forGetter(SharedMembership::storage),
            UUIDUtil.CODEC.fieldOf("member").forGetter(SharedMembership::member)
    ).apply(instance, SharedMembership::new));

    public static final StreamCodec<ByteBuf, SharedMembership> STREAM_CODEC = StreamCodec.composite(
            UUIDUtil.STREAM_CODEC, SharedMembership::storage,
            UUIDUtil.STREAM_CODEC, SharedMembership::member,
            SharedMembership::new
    );
}
