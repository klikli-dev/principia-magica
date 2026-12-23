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
 * Which rule a seal shows and applies. Every mode keeps its own settings in the {@link SealConfig}, so switching the mode does not lose them.
 */
public enum SealMode implements StringRepresentable {
    /**
     * Shows the first kinds the container holds. Does not sort.
     */
    CONTENTS("contents"),
    /**
     * Matches the item and tag entries. Sorts with them, when at least one entry is set.
     */
    ITEMS("items"),
    /**
     * Matches the attribute rules of the code-defined filter. Sorts with them, when at least one rule is set.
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
