// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.LenientLists;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The last known craftables of a workshop, saved with the server, so a workshop whose board or golems are not loaded can still show what it makes, and
 * take an order for it. Refreshed whenever the workshop is loaded and counted, see {@link Workshops#cacheCraftables}. Bounded: at most
 * {@link #MAX_ENTRIES} craftables are kept per workshop.
 */
public final class CraftableCache {

    /**
     * The most craftables kept per workshop. Bounds the saved form.
     */
    public static final int MAX_ENTRIES = 64;

    /**
     * How old a kept count may get before it is written again, even if the counts did not change, so the game time of the copy stays recent.
     */
    public static final long REFRESH_TICKS = 1200L;

    private CraftableCache() {
    }

    /**
     * One craftable as it was last counted.
     *
     * @param result   the item, a stack of one
     * @param perCraft how many items one craft of its recipe makes
     * @param amount   how many the workshop's storage held when counted
     */
    public record Entry(ItemStack result, int perCraft, int amount) {
        public static final Codec<Entry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ItemStack.CODEC.fieldOf("result").forGetter(Entry::result),
                Codec.intRange(1, 4096).fieldOf("per_craft").forGetter(Entry::perCraft),
                Codec.intRange(0, Integer.MAX_VALUE).fieldOf("amount").forGetter(Entry::amount)
        ).apply(instance, Entry::new));

        public Entry {
            result = result.copyWithCount(1);
        }

        /**
         * Compares the item with its components, not the stack's identity: a count copied into a new stack is the same count, so an unchanged count does
         * not mark the save dirty, see {@link Workshops#cacheCraftables}.
         */
        @Override
        public boolean equals(Object other) {
            return other instanceof Entry that
                    && ItemStack.isSameItemSameComponents(this.result, that.result)
                    && this.perCraft == that.perCraft
                    && this.amount == that.amount;
        }

        @Override
        public int hashCode() {
            return Objects.hash(this.result.getItem(), this.perCraft, this.amount);
        }
    }

    /**
     * The craftables of one workshop, and the game time they were counted at.
     *
     * @param asOf   the game time of the count
     * @param entries the craftables, in the order the board lists them, at most {@link #MAX_ENTRIES}
     */
    public record Cached(long asOf, List<Entry> entries) {
        public static final Codec<Cached> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.LONG.fieldOf("as_of").forGetter(Cached::asOf),
                LenientLists.of(Entry.CODEC, "cached craftable")
                        .validate(entries -> entries.size() > MAX_ENTRIES ? DataResult.error(() -> "Too many cached craftables") : DataResult.success(entries))
                        .fieldOf("entries").forGetter(Cached::entries)
        ).apply(instance, Cached::new));

        public Cached {
            entries = List.copyOf(entries.size() > MAX_ENTRIES ? entries.subList(0, MAX_ENTRIES) : entries);
        }
    }

    /**
     * @return the entry of the craftable the cache holds for the result, if any
     */
    public static Optional<Entry> find(Optional<Cached> cached, ItemStack result) {
        if (cached.isEmpty()) {
            return Optional.empty();
        }

        ItemStack wanted = result.copyWithCount(1);
        return cached.get().entries().stream()
                .filter(entry -> ItemStack.isSameItemSameComponents(entry.result(), wanted))
                .findFirst();
    }
}
