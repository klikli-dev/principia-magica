// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;

/**
 * The machine data of a linked machine part: the kind of block it is and the role of each side. The block is the kind a machine tablet names, see
 * {@link WorkshopPart}: any machine of the kind is used, so the kind is the block's id and not the position.
 * <p>
 * A side that has no role is {@link MachineSide#ANY}. A newly marked machine starts with every side unset, so any side is tried in the generic face
 * order unless the player marks sides, see {@link MachineSide#ANY}; a machine of a kind already in the workshop takes the sides of the last one of its
 * kind, see {@code WorkshopBoards}. Legacy {@code fuel} fields in saved data are ignored when decoding.
 *
 * @param block the id of the machine's block, such as {@code minecraft:furnace}
 * @param sides the role of each side that has one (non-{@link MachineSide#ANY})
 */
public record Machine(Identifier block, Map<Direction, MachineSide> sides) {

    public static final Codec<Machine> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("block").forGetter(Machine::block),
            Codec.unboundedMap(Direction.CODEC, MachineSide.CODEC).optionalFieldOf("sides", Map.of()).forGetter(Machine::sides)
    ).apply(instance, Machine::new));

    public static final StreamCodec<ByteBuf, Machine> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, Machine::block,
            ByteBufCodecs.<ByteBuf, Direction, MachineSide, Map<Direction, MachineSide>>map(HashMap::new, Direction.STREAM_CODEC, MachineSide.STREAM_CODEC),
            Machine::sides,
            Machine::new
    );

    public Machine {
        if (sides == null || sides.isEmpty()) {
            sides = Map.of();
        } else {
            Map<Direction, MachineSide> cleaned = new EnumMap<>(Direction.class);
            for (Map.Entry<Direction, MachineSide> entry : sides.entrySet()) {
                if (entry.getValue() != null && entry.getValue() != MachineSide.ANY) {
                    cleaned.put(entry.getKey(), entry.getValue());
                }
            }
            sides = cleaned.isEmpty() ? Map.of() : Map.copyOf(cleaned);
        }
    }

    /**
     * @return the machine of the block with every side unset, so any side is tried in the generic face order
     */
    public static Machine of(Identifier block) {
        return new Machine(block, Map.of());
    }

    /**
     * @return the role of the side, {@link MachineSide#ANY} if it has none
     */
    public MachineSide sideOf(Direction side) {
        return this.sides.getOrDefault(side, MachineSide.ANY);
    }

    /**
     * @return the machine with the roles of its sides replaced
     */
    public Machine withSides(Map<Direction, MachineSide> newSides) {
        return new Machine(this.block, newSides);
    }
}
