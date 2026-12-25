// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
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

    /**
     * The role a sneak-click on a face sets: any, then input, fuel, output, and any again.
     *
     * @return the role after this one in the cycle
     */
    public MachineSide next() {
        return values()[(this.ordinal() + 1) % values().length];
    }

    /**
     * @return the role's name as the screens and the messages show it
     */
    public Component displayName() {
        return Component.translatable("gui.principiamagica.machine_side." + this.getSerializedName());
    }

    /**
     * @return the name of a face of a block, as the messages show it, such as "Top"
     */
    public static Component faceName(Direction face) {
        return Component.translatable("gui.principiamagica.machine_side.face." + face.getSerializedName());
    }
}
