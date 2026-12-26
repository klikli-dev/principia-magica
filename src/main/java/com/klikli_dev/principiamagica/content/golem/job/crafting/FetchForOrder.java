// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems.StorageContainer;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.DeliveryRecords;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.OrderAccounting;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.Optional;

/**
 * Fetches the results of an order to the player from stock: an idle golem walks to a loaded container that holds some above its own stock target,
 * and moves what the order still needs from there straight into the player's record, see {@link CraftPlanning#fetchForRecord}. It runs before the
 * golem starts a craft, and the golems craft only what the stock cannot cover, so an item in stock is not crafted needlessly.
 * <p>
 * A fetch is one step, so no run and no claim is involved: the items never sit in a pouch.
 */
public class FetchForOrder extends MoveToAndInteract {

    public FetchForOrder() {
        super(Map.of(), 1.0F);
    }

    @Override
    protected GolemTask.TaskType taskType() {
        return GolemTask.TaskType.DELIVER;
    }

    @Override
    protected ItemStack displayItem(ServerLevel level, GolemEntity golem, BlockPos target) {
        return blockItem(level, target);
    }

    @Override
    protected BlockPos approachPos(ServerLevel level, GolemEntity golem, BlockPos target) {
        return ContainerAccess.standBeside(level, golem, target);
    }

    @Override
    protected Optional<BlockPos> findTarget(ServerLevel level, GolemEntity golem) {
        if (golem.getLoad() != null) {
            // A golem carrying a production's raw items only delivers them, see CollectForProduction
            return Optional.empty();
        }
        return pick(level, golem).map(pick -> pick.container().pos());
    }

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return pick(level, golem).filter(pick -> pick.container().pos().equals(pos)).isPresent();
    }

    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        pick(level, golem).filter(pick -> pick.container().pos().equals(pos))
                .ifPresent(pick -> CraftPlanning.fetchForRecord(level, pick.workshop(), pick.order(), pick.container(), pick.result()));
    }

    /**
     * @param workshop  the workshop of the order
     * @param order     the order to the player that the fetch is for
     * @param container the loaded container to fetch from
     * @param result    the item, a stack of one
     */
    private record Pick(Workshop workshop, Order order, StorageContainer container, ItemStack result) {
    }

    /**
     * The first open order to a player, in priority order, that the golem's storage can fetch for now: a loaded container holds some above its target,
     * the order still needs some, and the player's record has room for some. Empty for a golem that is busy with a run, or whose membership settles.
     */
    static Optional<Pick> pick(ServerLevel level, GolemEntity golem) {
        if (golem.getCraftRun() != null || golem.membershipSettling()) {
            return Optional.empty();
        }

        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        Optional<Workplace> place = golem.getWorkplace(level);
        if (workshop.isEmpty() || place.isEmpty()
                || workshop.get().orders().stream().noneMatch(order -> order.toPlayer() && !order.finished() && order.placedBy().isPresent())) {
            return Optional.empty();
        }

        StorageIndex index = new StorageIndex(level, place.get());
        for (Order order : workshop.get().orders()) {
            if (!order.toPlayer() || order.finished() || order.placedBy().isEmpty()) {
                continue;
            }

            int free = OrderAccounting.free(level, workshop.get(), order);
            for (StorageContainer container : index.linked()) {
                if (!level.isLoaded(container.pos())) {
                    continue;
                }

                int takeable = Math.min(free, CraftPlanning.takeable(level, container, order.result().copyWithCount(1)));
                if (takeable > 0 && DeliveryRecords.room(level, order.id(), order.result().copyWithCount(takeable)) > 0) {
                    return Optional.of(new Pick(workshop.get(), order, container, order.result().copyWithCount(1)));
                }
            }
        }
        return Optional.empty();
    }
}
