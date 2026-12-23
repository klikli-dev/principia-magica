// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

import java.util.Locale;

/**
 * The kinds of blocks a workshop can link. Each kind is one block type; a part of a kind does what the kind is for, and is never a container of
 * the golems' storage. Adding a kind means adding a constant here and its block; nothing else in the workshop code names the blocks.
 */
public enum PartKind implements StringRepresentable {
    /**
     * A tablet shelf: nine Recipe Tablets whose recipes the workshop's golems may craft.
     */
    SHELF;

    public static final Codec<PartKind> CODEC = StringRepresentable.fromEnum(PartKind::values);

    public static final StreamCodec<ByteBuf, PartKind> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(index -> values()[index], PartKind::ordinal);

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
