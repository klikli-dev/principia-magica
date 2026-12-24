// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The containers a workshop's orders may deliver to: the links of its shared storage, which the golems of the workshop share. The links are saved
 * with the storage, so they are known while the golems are unloaded. A delivery place must be one of these links; an order or a setting that names
 * another position is refused.
 */
public final class WorkshopDelivery {

    private WorkshopDelivery() {
    }

    /**
     * @return the links of the workshop's storage, one per position, in link order, with their roles. Empty if the workshop has no live storage.
     */
    public static List<ContainerLink> links(ServerLevel level, Workshop workshop) {
        List<ContainerLink> links = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        for (ContainerLink link : WorkshopBoards.liveStorage(level, workshop)
                .flatMap(storage -> SharedStorages.of(level).links(storage))
                .orElse(List.of())) {
            // a double chest is one container: both halves of a loaded one count once, whichever half was linked
            BlockPos key = level.isLoaded(link.pos()) ? StorageItems.canonical(level, link.pos()) : link.pos();
            if (seen.add(key)) {
                links.add(link);
            }
        }
        return List.copyOf(links);
    }

    /**
     * @return the linked container positions of the workshop's storage, in link order. Empty if the workshop has no live storage.
     */
    public static List<BlockPos> targets(ServerLevel level, Workshop workshop) {
        return links(level, workshop).stream().map(ContainerLink::pos).toList();
    }

    /**
     * @return whether the position is a delivery place of the workshop: one of its linked containers
     */
    public static boolean linked(ServerLevel level, Workshop workshop, BlockPos pos) {
        BlockPos key = keyOf(level, pos);
        return links(level, workshop).stream().anyMatch(link -> keyOf(level, link.pos()).equals(key));
    }

    /**
     * @return the position that names a container for the delivery: a double chest has one, whichever half is meant
     */
    public static BlockPos keyOf(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) ? StorageItems.canonical(level, pos) : pos;
    }

    /**
     * @return whether a delivery place is valid for the workshop: empty means the storage rules choose, and a position must be a linked container
     */
    public static boolean valid(ServerLevel level, Workshop workshop, Optional<BlockPos> delivery) {
        return delivery.isEmpty() || linked(level, workshop, delivery.get());
    }
}
