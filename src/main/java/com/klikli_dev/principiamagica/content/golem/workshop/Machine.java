// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The machine data of a linked machine part: the kind of block it is, the role of each side, and its fuel target. The block is the kind a machine
 * tablet names, see {@link WorkshopPart}: any machine of the kind is used, so the kind is the block's id and not the position.
 * <p>
 * A side that has no role is {@link MachineSide#ANY}. A newly marked machine takes the sides of the last machine of its kind in the workshop, see
 * {@link #of}; without such a machine, a furnace-family block gets its vanilla layout, see {@link #presetSides}.
 *
 * @param block the id of the machine's block, such as {@code minecraft:furnace}
 * @param sides the role of each side that has one
 * @param fuel  the fuel the machine should hold, if it takes fuel, see {@link Fuel}
 */
public record Machine(Identifier block, Map<Direction, MachineSide> sides, Optional<Fuel> fuel) {

    /**
     * The fuel a machine keeps: an item and the amount the machine holds of it. The item is a kind, any item with its components is matched by
     * {@link #matches}.
     *
     * @param item   the id of the fuel item
     * @param amount how much fuel the machine keeps, at least one
     */
    public record Fuel(Identifier item, int amount) {

        /**
         * The most fuel a machine keeps as its target. Bounds the saved form.
         */
        public static final int MAX_AMOUNT = 64;

        public static final Codec<Fuel> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Identifier.CODEC.fieldOf("item").forGetter(Fuel::item),
                Codec.intRange(1, MAX_AMOUNT).fieldOf("amount").forGetter(Fuel::amount)
        ).apply(instance, Fuel::new));

        public static final StreamCodec<ByteBuf, Fuel> STREAM_CODEC = StreamCodec.composite(
                Identifier.STREAM_CODEC, Fuel::item,
                ByteBufCodecs.VAR_INT, Fuel::amount,
                Fuel::new
        );

        /**
         * @return true if the stack is the fuel item, whatever its count and components
         */
        public boolean matches(ItemStack stack) {
            return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(this.item);
        }
    }

    public static final Codec<Machine> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Identifier.CODEC.fieldOf("block").forGetter(Machine::block),
            Codec.unboundedMap(Direction.CODEC, MachineSide.CODEC).optionalFieldOf("sides", Map.of()).forGetter(Machine::sides),
            Fuel.CODEC.optionalFieldOf("fuel").forGetter(Machine::fuel)
    ).apply(instance, Machine::new));

    public static final StreamCodec<ByteBuf, Machine> STREAM_CODEC = StreamCodec.composite(
            Identifier.STREAM_CODEC, Machine::block,
            ByteBufCodecs.<ByteBuf, Direction, MachineSide, Map<Direction, MachineSide>>map(HashMap::new, Direction.STREAM_CODEC, MachineSide.STREAM_CODEC),
            Machine::sides,
            ByteBufCodecs.optional(Fuel.STREAM_CODEC), Machine::fuel,
            Machine::new
    );

    public Machine {
        sides = sides == null ? Map.of() : Map.copyOf(sides);
        fuel = fuel == null ? Optional.empty() : fuel;
    }

    /**
     * @return the machine of the block with the sides of its kind's preset, and no fuel
     */
    public static Machine of(Identifier block) {
        return new Machine(block, presetSides(block), Optional.empty());
    }

    /**
     * The vanilla layout of a furnace-family block: ingredients from the top, fuel from the horizontal faces, results from the bottom. A furnace's
     * top takes any item into its ingredient slot, and its horizontal faces only into the fuel slot, so this layout keeps coal out of the ingredients.
     *
     * @return the roles of the block's sides, or no roles for any other block, which then tries any side
     */
    public static Map<Direction, MachineSide> presetSides(Identifier block) {
        if (!FURNACE_KINDS.contains(block)) {
            return Map.of();
        }

        Map<Direction, MachineSide> sides = new EnumMap<>(Direction.class);
        sides.put(Direction.UP, MachineSide.INPUT);
        sides.put(Direction.DOWN, MachineSide.OUTPUT);
        for (Direction side : Direction.Plane.HORIZONTAL) {
            sides.put(side, MachineSide.FUEL);
        }
        return Map.copyOf(sides);
    }

    /**
     * The furnace-family blocks, whose sides have the vanilla layout of {@link #presetSides}.
     */
    private static final Set<Identifier> FURNACE_KINDS = Set.of(
            Identifier.fromNamespaceAndPath("minecraft", "furnace"),
            Identifier.fromNamespaceAndPath("minecraft", "blast_furnace"),
            Identifier.fromNamespaceAndPath("minecraft", "smoker"));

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
        return new Machine(this.block, newSides, this.fuel);
    }

    /**
     * @return the machine with its fuel target replaced
     */
    public Machine withFuel(Optional<Fuel> newFuel) {
        return new Machine(this.block, this.sides, newFuel);
    }
}
