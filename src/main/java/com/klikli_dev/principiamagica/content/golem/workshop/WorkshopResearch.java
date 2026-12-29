// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.modonomicon.research.ResearchServices;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The planning research a workshop's owner has reached. Research is read from the owner while they are online; the level is saved on the workshop, so
 * an owner who is offline keeps what they had.
 */
public final class WorkshopResearch {

    /**
     * The fact of the first planning research.
     */
    public static final Identifier PLANNING = PrincipiaMagica.loc("golem_planning");
    /**
     * The fact of the second planning research.
     */
    public static final Identifier LONG_PLANNING = PrincipiaMagica.loc("golem_long_planning");

    private WorkshopResearch() {
    }

    /**
     * @return the planning research the player holds: none, the first, or the second
     */
    public static int levelOf(ServerPlayer player) {
        var state = ResearchServices.state().getStateFor(player);
        if (state.hasFact(LONG_PLANNING)) {
            return 2;
        }
        return state.hasFact(PLANNING) ? 1 : 0;
    }

    /**
     * @return the planning research of the workshop: its owner's, if they are online, else the one saved last
     */
    public static int levelOf(ServerLevel level, Workshop workshop) {
        return workshop.owner()
                .map(owner -> level.getServer().getPlayerList().getPlayer(owner))
                .map(WorkshopResearch::levelOf)
                .orElse(workshop.research());
    }

    /**
     * Saves the research of every workshop whose owner is online, once a second.
     */
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % Productions.TICKS_PER_SECOND == 0) {
            save(server.overworld());
        }
    }

    /**
     * Saves on each workshop what {@link #levelOf(ServerLevel, Workshop)} says now.
     */
    public static void save(ServerLevel level) {
        Workshops data = Workshops.of(level);
        for (Workshop workshop : data.all()) {
            int reached = levelOf(level, workshop);
            if (reached != workshop.research()) {
                data.update(workshop.id(), current -> current.withResearch(reached));
            }
        }
    }
}
