// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.readings;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What a player knows of the principles: the items the player has read, and the reading chains the player has already used up. Attached to
 * the player as the {@code principiamagica:readings} attachment.
 * <p>
 * Immutable: the with-methods return a new record. The sets are copied on construction.
 *
 * @param readItems   the item ids the player has read. Reading an item also records every item with the identical offering.
 * @param spentChains the chains of the readings the player has used once at a Scribe's Desk. A spent chain stays known, but no desk may
 *                    use it again, on any papyrus.
 */
public record ReadingsData(Set<Identifier> readItems, Set<Chain> spentChains) {

    public static final ReadingsData EMPTY = new ReadingsData(Set.of(), Set.of());

    public static final MapCodec<ReadingsData> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.listOf().optionalFieldOf("read_items", List.of()).forGetter(data -> List.copyOf(data.readItems())),
            Chain.CODEC.listOf().optionalFieldOf("spent_chains", List.of()).forGetter(data -> List.copyOf(data.spentChains()))
    ).apply(instance, (readItems, spentChains) -> new ReadingsData(Set.copyOf(readItems), Set.copyOf(spentChains))));

    public ReadingsData {
        readItems = Set.copyOf(readItems);
        spentChains = Set.copyOf(spentChains);
    }

    /**
     * @return true if the item with the id has been read.
     */
    public boolean isRead(Identifier item) {
        return this.readItems.contains(item);
    }

    /**
     * @return true if the chain is a spent reading, used up at a desk.
     */
    public boolean isSpent(Chain chain) {
        return this.spentChains.contains(chain);
    }

    /**
     * @return the data with the items added to the read items. The same data if they were all read already.
     */
    public ReadingsData withRead(Collection<Identifier> items) {
        if (this.readItems.containsAll(items)) {
            return this;
        }
        Set<Identifier> read = new HashSet<>(this.readItems);
        read.addAll(items);
        return new ReadingsData(read, this.spentChains);
    }

    /**
     * @return the data with the item removed from the read items.
     */
    public ReadingsData withoutRead(Identifier item) {
        if (!this.readItems.contains(item)) {
            return this;
        }
        Set<Identifier> read = new HashSet<>(this.readItems);
        read.remove(item);
        return new ReadingsData(read, this.spentChains);
    }

    /**
     * @return the data with the chains added to the spent chains. The same data if they were all spent already.
     */
    public ReadingsData withSpent(Collection<Chain> chains) {
        if (this.spentChains.containsAll(chains)) {
            return this;
        }
        Set<Chain> spent = new HashSet<>(this.spentChains);
        spent.addAll(chains);
        return new ReadingsData(this.readItems, spent);
    }

    /**
     * @return the data without any read items and without any spent chains: a full reset of the readings, spent readings included.
     */
    public ReadingsData withoutReadItems() {
        return new ReadingsData(Set.of(), Set.of());
    }
}
