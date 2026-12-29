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
 * What a golem does with one side of a machine. A machine's sides are the faces of its block. A side without a role is {@link #ANY}: the golems try any
 * sides in a fixed face order and use the one face that takes or gives what they need, see {@link MachineAccess}.
 */
public enum MachineSide implements StringRepresentable {
    /**
     * Any role: the golems use the fixed face order for the operation, top first for input and bottom first for output, and the first face whose
     * capability takes or gives what is needed is used alone. Marking a side overrides this.
     */
    ANY,
    /**
     * Ingredients go in here, and nothing else. Every marked face is tried, and what its capability takes is the player's choice.
     */
    INPUT,
    /**
     * Results come out here, and nothing else is taken. Every marked face is tried, and what its capability gives is the player's choice.
     */
    OUTPUT;

    /**
     * Decodes a side role by name. Legacy {@code "fuel"} entries from older saves map to {@link #ANY} so saved workshops and dropped boards load
     * without errors.
     */
    public static final Codec<MachineSide> CODEC = Codec.STRING.xmap(
            name -> switch (name) {
                case "input" -> INPUT;
                case "output" -> OUTPUT;
                default -> ANY;
            },
            MachineSide::getSerializedName
    );

    public static final StreamCodec<ByteBuf, MachineSide> STREAM_CODEC = ByteBufCodecs.VAR_INT.map(index -> values()[index], MachineSide::ordinal);

    @Override
    public String getSerializedName() {
        return this.name().toLowerCase(Locale.ROOT);
    }

    /**
     * The role a sneak-click on a face sets: any, then input, output, and any again.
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
