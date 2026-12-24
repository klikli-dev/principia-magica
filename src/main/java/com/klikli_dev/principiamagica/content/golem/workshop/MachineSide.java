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
 * What a golem does with one side of a machine. A machine's sides are the faces of its block: a furnace takes ingredients from its top, fuel from
 * its horizontal faces, and gives its results out of its bottom. The ordinals are saved and synced: append only.
 */
public enum MachineSide implements StringRepresentable {
    /**
     * Any role: the golem tries the side for what it needs, whatever the side takes. Ingredients may land in a fuel slot on such a side, so a
     * machine whose sides mix the slots should get explicit roles.
     */
    ANY,
    /**
     * Ingredients go in here, and nothing else.
     */
    INPUT,
    /**
     * Fuel goes in here, and nothing else.
     */
    FUEL,
    /**
     * Results come out here, and nothing else is taken.
     */
    OUTPUT;

    public static final Codec<MachineSide> CODEC = StringRepresentable.fromEnum(MachineSide::values);

    public static final StreamCodec<ByteBuf, MachineSide> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(index -> values()[index], MachineSide::ordinal);

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
