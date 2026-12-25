// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import net.minecraft.server.level.ServerLevel;

import java.util.List;
import java.util.UUID;

/**
 * Whether a workshop is asleep: part of it is not loaded, so what it shows and does is not the whole picture. Asked without loading a chunk. A
 * workshop is asleep when its board's chunk, a linked part's chunk, a linked container's chunk, or the golem of its storage that is not in the level
 * is not loaded.
 */
public final class WorkshopSleep {

    private WorkshopSleep() {
    }

    /**
     * @return whether any part of the workshop is not loaded now
     */
    public static boolean asleep(ServerLevel level, Workshop workshop) {
        if (workshop.board().isPresent() && !level.hasChunkAt(workshop.board().get().pos())) {
            return true;
        }

        for (WorkshopPart part : workshop.parts()) {
            if (!level.hasChunkAt(part.pos())) {
                return true;
            }
        }

        UUID storage = WorkshopBoards.liveStorage(level, workshop).orElse(null);
        if (storage == null) {
            return false;
        }

        for (UUID member : SharedStorages.of(level).members(storage)) {
            if (!(level.getEntity(member) instanceof GolemEntity)) {
                return true;
            }
        }

        List<ContainerLink> links = SharedStorages.of(level).links(storage).orElse(List.of());
        for (ContainerLink link : links) {
            if (!level.hasChunkAt(link.pos())) {
                return true;
            }
        }
        return false;
    }
}
