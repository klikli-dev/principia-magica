// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Whether a workshop is asleep: part of it is not loaded, so what it shows and does is not the whole picture. Asked without loading a chunk.
 * <p>
 * Two things can be asleep. The parts: a board, a workshop part or a linked container whose chunk is not loaded. The golems: a member of the storage
 * that is not in the level, whose last known spot is in a chunk that is not loaded. A member that is not in the level for any other reason, such as
 * a golem picked up and kept as an item, or a member with no known spot, does not put the workshop to sleep: nothing is unloaded then. A storage in
 * another dimension is not this level's to sleep.
 * <p>
 * A sleep explains a state only where the unloaded part can cause it, see {@link Sleep#explains}: a far golem does not explain a container that has
 * no room.
 */
public final class WorkshopSleep {

    /**
     * The states a golem that is not loaded can cause. A missing golem makes an order wait for a golem, or for the ingredients its storage holds, or
     * it is the golem whose tablet has no recipe.
     */
    private static final Set<OrderAccounting.State> GOLEM_STATES = EnumSet.of(OrderAccounting.State.NO_GOLEM, OrderAccounting.State.NO_STORAGE,
            OrderAccounting.State.NO_RECIPE, OrderAccounting.State.WAITING_INGREDIENTS, OrderAccounting.State.QUEUED, OrderAccounting.State.COLLECTING,
            OrderAccounting.State.ON_THE_WAY);

    private WorkshopSleep() {
    }

    /**
     * What is asleep in a workshop, see {@link WorkshopSleep}.
     *
     * @param parts  whether a part of the workshop, its board, a part or a linked container, is not loaded
     * @param golems whether a golem of its storage may be in a chunk that is not loaded
     */
    public record Sleep(boolean parts, boolean golems) {

        /**
         * @return whether the workshop is asleep at all
         */
        public boolean asleep() {
            return this.parts || this.golems;
        }

        /**
         * Whether the sleep can be the reason of a waiting state: an unloaded part can be the reason of any state, an unloaded golem only of the states
         * in {@link WorkshopSleep#GOLEM_STATES}. Any other state is the workshop's own, and is shown as it is.
         *
         * @param state a waiting state of an order
         * @return whether the state is shown as asleep
         */
        public boolean explains(OrderAccounting.State state) {
            return this.parts || (this.golems && GOLEM_STATES.contains(state));
        }
    }

    /**
     * @return what is asleep in the workshop, see {@link Sleep}. Never loads a chunk.
     */
    public static Sleep of(ServerLevel level, Workshop workshop) {
        UUID storage = WorkshopBoards.liveStorage(level, workshop).orElse(null);
        return new Sleep(partsAsleep(level, workshop), storage != null && golemMayBeAsleep(level, storage));
    }

    /**
     * @return whether any part of the workshop is not loaded now, see {@link Sleep#parts}
     */
    public static boolean asleep(ServerLevel level, Workshop workshop) {
        return of(level, workshop).asleep();
    }

    /**
     * @return whether a part of the workshop does not tick now: its board, a part, or a linked container
     */
    private static boolean partsAsleep(ServerLevel level, Workshop workshop) {
        if (workshop.board().isPresent() && !ticking(level, workshop.board().get().pos())) {
            return true;
        }

        for (WorkshopPart part : workshop.parts()) {
            if (!ticking(level, part.pos())) {
                return true;
            }
        }

        Optional<UUID> storage = WorkshopBoards.liveStorage(level, workshop);
        if (storage.isEmpty()) {
            return false;
        }

        for (ContainerLink link : SharedStorages.of(level).links(storage.get()).orElse(List.of())) {
            if (!ticking(level, link.pos())) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return whether the position is in a chunk that ticks: loaded, and in the entity ticking range of a player. A chunk that is still in memory after
     * its players went away is loaded but does not tick: its golems and machines do not run, so the workshop is asleep there too. Never loads a chunk.
     */
    private static boolean ticking(ServerLevel level, BlockPos pos) {
        return level.isPositionEntityTicking(pos);
    }

    /**
     * @return whether a golem of the storage may be asleep: it is a member of a storage in this level's dimension, and it is either in the level in a
     * chunk that does not tick, or not in the level with its last known spot in a chunk that does not tick. A member with no known spot, or one that is
     * gone from a ticking spot, is not asleep.
     */
    public static boolean golemMayBeAsleep(ServerLevel level, UUID storage) {
        SharedStorages shared = SharedStorages.of(level);
        if (shared.dimension(storage).filter(level.dimension()::equals).isEmpty()) {
            return false;
        }

        for (UUID member : shared.members(storage)) {
            if (level.getEntity(member) instanceof GolemEntity golem) {
                if (!ticking(level, golem.blockPosition())) {
                    return true;
                }
                continue;
            }

            Optional<BlockPos> spot = shared.lastSeen(storage, member);
            if (spot.isPresent() && !ticking(level, spot.get())) {
                return true;
            }
        }
        return false;
    }
}
