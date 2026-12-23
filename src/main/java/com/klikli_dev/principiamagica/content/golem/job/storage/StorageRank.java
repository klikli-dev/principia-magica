// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.storage;

import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;

/**
 * How settled an item is: the one abstraction the storage job moves items by. An item only ever moves to a strictly higher rank, so the
 * golem cannot bounce an item back and forth.
 * <ul>
 * <li>{@link #MISPLACED}: an item in a sealed sorted container that its seal does not admit. It is only taken out, to a sorted home or a catch-all.</li>
 * <li>{@link #CARRIED}: held by the golem. Any container rank is better.</li>
 * <li>{@link #CATCH_ALL}: a catch-all container takes any item. Items there move on only when a sorted container has a home for them.</li>
 * <li>{@link #SORTED}: a sorted container takes only the kinds it admits, and only while it has room.</li>
 * </ul>
 * Whether a container admits a stack is decided by {@link StorageItems#accepts}, which takes the seals of a container into account.
 */
public enum StorageRank {
    /**
     * An item in a sealed container that the seal does not admit. Lowest, so it only moves up.
     */
    MISPLACED(0),
    /**
     * Held by the golem. Any container rank is better.
     */
    CARRIED(1),
    /**
     * A catch-all container takes any item. Items there move on only when a sorted container has a home for them.
     */
    CATCH_ALL(2),
    /**
     * A sorted container takes only the kinds it admits, and only while it has room.
     */
    SORTED(3);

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
}
