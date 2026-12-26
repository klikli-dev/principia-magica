// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.GroupKind;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Whether a seal can keep items in stock where it is: only crafting golems do, in the containers they deposit into. The server decides it, see
 * {@link SealMenu}.
 */
public enum SealStockStatus {
    /** A crafting golem has linked the container as Deposit or as Supply and deposit. */
    READY,
    /** The seal is still an item in the player's inventory. */
    NOT_PLACED,
    /** No crafting golem has linked the container. */
    NO_CRAFTER,
    /** Crafting golems only take from the container. */
    SUPPLY_ONLY;

    /**
     * The status of a seal that is mounted on the block at the position. Looks at the links of the shared groups of crafting golems, which are
     * saved, and at the loaded crafting golems. No chunk is loaded.
     */
    public static SealStockStatus of(ServerLevel level, BlockPos support) {
        if (!level.isLoaded(support)) {
            return NO_CRAFTER;
        }

        List<BlockPos> container = StorageItems.halves(level, StorageItems.canonical(level, support));
        List<ContainerLink> links = new ArrayList<>(SharedStorages.of(level).links(GroupKind.CRAFTING, level.dimension()));
        for (GolemEntity golem : level.getEntities(EntityTypeRegistry.GOLEM.get(),
                golem -> golem.groupKind().filter(kind -> kind == GroupKind.CRAFTING).isPresent())) {
            golem.getWorkplace(level).ifPresent(workplace -> links.addAll(workplace.links()));
        }

        List<ContainerRole> roles = links.stream().filter(link -> container.contains(link.pos())).map(ContainerLink::role).toList();
        if (roles.stream().anyMatch(ContainerRole::canDeposit)) {
            return READY;
        }
        return roles.stream().anyMatch(ContainerRole::canSupply) ? SUPPLY_ONLY : NO_CRAFTER;
    }

    /**
     * @return the last part of the lang key of the text that explains the status
     */
    public String key() {
        return this.name().toLowerCase(Locale.ROOT);
    }
}
