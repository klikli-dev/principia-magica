// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.readings;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What a player knows of the principles: the items the player has read. Attached to the player as the {@code principiamagica:readings}
 * attachment.
 * <p>
 * Immutable: the with-methods return a new record. The sets are copied on construction.
 *
 * @param readItems the item ids the player has read. Reading an item also records every item with the identical offering.
 */
public record ReadingsData(Set<Identifier> readItems) {

    public static final ReadingsData EMPTY = new ReadingsData(Set.of());

    public static final MapCodec<ReadingsData> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            Identifier.CODEC.listOf().optionalFieldOf("read_items", List.of()).forGetter(data -> List.copyOf(data.readItems()))
    ).apply(instance, readItems -> new ReadingsData(Set.copyOf(readItems))));

    public ReadingsData {
        readItems = Set.copyOf(readItems);
    }

    /**
     * @return true if the item with the id has been read.
     */
    public boolean isRead(Identifier item) {
        return this.readItems.contains(item);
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
        return new ReadingsData(read);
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
        return new ReadingsData(read);
    }

    /**
     * @return the data without any read items.
     */
    public ReadingsData withoutReadItems() {
        return new ReadingsData(Set.of());
    }
}
