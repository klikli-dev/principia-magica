// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * Which filter a seal uses: its Items entries, or its attribute rules. Each filter keeps its own settings in the {@link SealConfig}, so switching
 * does not lose them. The active filter is the one selected; a filter with nothing set does not filter, and the seal shows what its container
 * holds.
 */
public enum SealMode implements StringRepresentable {
    /**
     * Matches the item and tag entries. Sorts with them, when at least one entry is set.
     */
    ITEMS("items"),
    /**
     * Matches the attribute rules. Sorts with them, when at least one rule is set.
     */
    ATTRIBUTES("attributes");

    public static final Codec<SealMode> CODEC = StringRepresentable.fromEnum(SealMode::values);
    public static final StreamCodec<ByteBuf, SealMode> STREAM_CODEC = ByteBufCodecs.idMapper(id -> values()[id], SealMode::ordinal);

    private final String serializedName;

    SealMode(String serializedName) {
        this.serializedName = serializedName;
    }

    @Override
    public String getSerializedName() {
        return this.serializedName;
    }
}
