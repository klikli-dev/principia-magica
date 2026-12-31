// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Looks at the built parts of the workshops: a shelf, an archive, a work mat or a scribal orrery whose loaded position no longer holds a block of its kind
 * leaves its workshop, see {@link WorkshopParts#broken}. Each part is looked at once in every {@link WorkshopParts#LOOK_TICKS} ticks, at a phase of its
 * own, so the looks of the parts do not all fall on the same tick. A part at an unloaded position is never looked at as broken.
 * <p>
 * Machines are not looked at here: a machine that went away only ends its batch, see {@link MachineBatches#onServerTick}.
 */
public final class WorkshopPartWatch {

    private WorkshopPartWatch() {
    }

    /**
     * The server tick: every workshop's built parts that are due for a look are checked, and the broken ones are unlinked from their workshop.
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long now = server.getTickCount();
        Workshops data = Workshops.of(server.overworld());
        for (Workshop workshop : data.all()) {
            look(server, data, workshop.id(), now);
        }
    }

    /**
     * Looks at the parts of the workshop that are due at the tick, and unlinks the broken ones. Does nothing for a workshop without a board, or whose
     * board's dimension is not loaded.
     *
     * @param now the game tick the look happens at
     */
    static void look(MinecraftServer server, Workshops data, UUID workshopId, long now) {
        Workshop workshop = data.get(workshopId).orElse(null);
        if (workshop == null || workshop.board().isEmpty()) {
            return;
        }

        ServerLevel level = server.getLevel(workshop.board().get().dimension());
        if (level == null) {
            return;
        }

        List<WorkshopPart> kept = new ArrayList<>(workshop.parts().size());
        boolean broken = false;
        for (WorkshopPart part : workshop.parts()) {
            boolean due = Math.floorMod(now + Math.floorMod(part.pos().hashCode(), WorkshopParts.LOOK_TICKS), WorkshopParts.LOOK_TICKS) == 0;
            if (due && WorkshopParts.broken(level, part)) {
                broken = true;
            } else {
                kept.add(part);
            }
        }

        if (broken) {
            data.put(workshop.withParts(kept));
            WorkshopRecipes.invalidate(workshop.id());
        }
    }
}
