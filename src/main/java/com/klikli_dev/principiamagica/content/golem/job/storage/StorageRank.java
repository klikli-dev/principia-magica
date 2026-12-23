// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.storage;

import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;

/**
 * How settled an item is: the one abstraction the storage job moves items by. An item only ever moves to a strictly higher rank, so the
 * golem cannot bounce an item back and forth. Carried items are the lowest rank, a catch-all container is above them, and a sorted container
 * is the highest. Later rank kinds (e.g. seals that outrank the contents of a sorted container) slot in here with a new value and
 * {@link #wants}.
 */
public enum StorageRank {
    /**
     * Held by the golem. Any container rank is better.
     */
    CARRIED(0),
    /**
     * A catch-all container takes any item. Items there move on only when a sorted container has a home for them.
     */
    CATCH_ALL(1),
    /**
     * A sorted container takes only the kinds it already holds, and only while it has room.
     */
    SORTED(2);

    private final int value;

    StorageRank(int value) {
        this.value = value;
    }

    /**
     * @return true if an item at this rank may move to the target rank. Only a strictly better rank is allowed.
     */
    public boolean canMoveTo(StorageRank target) {
        return target.value > this.value;
    }

    /**
     * @return the rank of a container with the given role, or null if the role is not a storage role
     */
    public static StorageRank ofRole(ContainerRole role) {
        return switch (role) {
            case SORTED -> SORTED;
            case CATCH_ALL -> CATCH_ALL;
            default -> null;
        };
    }

    /**
     * @return true if a container of this rank takes the stack in principle, ignoring its room. Only sorted containers judge the kind.
     */
    public boolean wants(ResourceHandler<ItemResource> handler, ItemStack stack) {
        return switch (this) {
            case CARRIED -> false;
            case CATCH_ALL -> true;
            case SORTED -> StorageItems.containsKind(handler, stack);
        };
    }
}
