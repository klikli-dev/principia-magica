// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workplace;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.capabilities.Capabilities;

import java.util.ArrayList;
import java.util.List;

/**
 * Zero-config workplace: a 9x9 footprint centred on the golem, plus any container touching the golem as BOTH.
 */
public final class WorkplaceDefaults {
    public static final int RADIUS = 4;
    /**
     * The footprint's ground is the block below the golem.
     */
    public static final int GROUND_OFFSET = 1;

    private WorkplaceDefaults() {
    }

    /**
     * Applies the default work area around the golem's current position when it has no footprints yet, e.g. when it is given an axiom.
     * The anchor moves to the current position so the footprint and the golem's home agree. Existing footprints and links are kept.
     */
    public static void applyIfEmpty(GolemEntity golem, ServerLevel level) {
        // A job without a zone, like storage, gets no default work area: its containers are all it needs, and it links them itself.
        if (golem.getSpec().job().map(job -> !job.value().hasZone()).orElse(false)) {
            return;
        }

        if (golem.getWorkplace(level).map(workplace -> workplace.initialized() || !workplace.footprintsIn(level.dimension()).isEmpty()).orElse(true)) {
            return;
        }

        BlockPos pos = golem.blockPosition();
        golem.setAnchor(GlobalPos.of(level.dimension(), pos));
        golem.updateWorkplace(current -> initialize(level, pos, current));
    }

    public static Workplace initialize(ServerLevel level, BlockPos anchor, Workplace workplace) {
        List<ContainerLink> links = new ArrayList<>(workplace.links());
        for (Direction direction : Direction.values()) {
            BlockPos pos = anchor.relative(direction);
            Direction side = direction.getOpposite();
            boolean alreadyLinked = links.stream().anyMatch(link -> link.pos().equals(pos));
            // A workshop part (a tablet shelf) exposes an item capability for pipes, but it is never a golem's container
            if (!alreadyLinked && !ContainerAccess.isWorkshopPart(level, pos) && level.getCapability(Capabilities.Item.BLOCK, pos, side) != null) {
                links.add(new ContainerLink(pos, side, ContainerRole.BOTH));
            }
        }

        List<WorkFootprint> footprints = new ArrayList<>(workplace.footprints().stream()
                .filter(footprint -> !footprint.isInDimension(level.dimension()))
                .toList());
        footprints.add(WorkFootprint.centered(anchor, RADIUS, anchor.getY() - GROUND_OFFSET).withDimension(level.dimension()));

        return workplace
                .withFootprints(footprints)
                .withLinks(links)
                .markInitialized();
    }
}
