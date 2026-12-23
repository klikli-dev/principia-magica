// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.storage;

import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;

/**
 * How settled an item is: the one abstraction the storage job moves items by. An item only ever moves to a strictly higher rank, so the
 * golem cannot bounce an item back and forth. From low to high:
 * <ul>
 * <li>{@link #CARRIED}: held by the golem. Any container rank is better.</li>
 * <li>{@link #INTAKE}: an intake container. The golem empties it, see {@link #canMoveTo}.</li>
 * <li>{@link #MISPLACED}: an item in a sealed sorted container that its seal does not admit. It can only move to a catch-all or a sorted home, never to an intake.</li>
 * <li>{@link #CATCH_ALL}: a catch-all container takes any item. Items there move on only when a sorted container has a home for them.</li>
 * <li>{@link #SORTED}: a sorted container without a filtering seal takes only the kinds it admits, and only while it has room.</li>
 * <li>{@link #SEALED}: a sorted container with a filtering seal, which admits what the seal admits. The best home.</li>
 * </ul>
 * Whether a container admits a stack is decided by {@link StorageItems#accepts}, which takes the seals of a container into account.
 */
public enum StorageRank {
    CARRIED(0),
    INTAKE(1),
    MISPLACED(2),
    CATCH_ALL(3),
    SORTED(4),
    SEALED(5);

    private final int value;

    StorageRank(int value) {
        this.value = value;
    }

    /**
     * @return true if an item at this rank may move to the target rank. Only a strictly better rank is allowed. Misplaced items are
     * ranked above intake, so they never move back into one.
     */
    public boolean canMoveTo(StorageRank target) {
        return target.value > this.value;
    }

    /**
     * @return the rank of a container with the given role, or null if the role is not a storage role. Sealed sorted containers are
     * {@link #SEALED} items, see {@link StorageItems#rankOf}.
     */
    public static StorageRank ofRole(ContainerRole role) {
        return switch (role) {
            case SORTED -> SORTED;
            case CATCH_ALL -> CATCH_ALL;
            case INTAKE -> INTAKE;
            default -> null;
        };
    }
}
