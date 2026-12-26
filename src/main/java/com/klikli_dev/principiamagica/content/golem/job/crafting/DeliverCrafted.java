// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.Optional;

/**
 * Puts the results of a finished batch into the container the run is for. The run ends when the pouch holds no more results of it. A full
 * container keeps the results in the pouch, with the status "no room", until it has room.
 * <p>
 * If the container is gone, the run ends at once: its results stay in the pouch and go back to the storage with the other leftovers. The same holds for
 * an order that is finished or gone, and for a golem outside its workshop; such a golem never reports no room for them. Only a golem whose membership
 * is still settling waits a moment, see {@link CraftPlanning.Delivery#SETTLING}.
 */
public class DeliverCrafted extends MoveToAndInteract {

    public DeliverCrafted() {
        super(Map.of(MemoryModuleTypeRegistry.CRAFT_DELIVER_COOLDOWN.value(), MemoryStatus.VALUE_ABSENT), 1.0F);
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
        CraftRun run = golem.getCraftRun();
        if (run == null || run.stage() != CraftStage.DELIVER) {
            return Optional.empty();
        }

        if (golem.getPouch().count(stack -> ItemStack.isSameItemSameComponents(stack, run.result())) == 0) {
            golem.endCraftRun();
            return Optional.empty();
        }

        // While the membership settles, the golem's workshop is not known yet: it waits, see onNoTarget, and neither ends the run nor reports a place
        if (golem.membershipSettling()) {
            return Optional.empty();
        }

        // An order that is gone or finished ends the run: its results go back to storage as leftovers.
        if (CraftPlanning.endIfOrderGone(level, golem)) {
            return Optional.empty();
        }

        // An order to the player goes to its record at the delivery place, which needs no room: the place is walked to, the record takes the results
        if (CraftPlanning.toRecord(level, golem, run.purpose())) {
            return CraftPlanning.recordPlaceOf(level, golem, run.purpose()).map(CraftContainer::pos);
        }

        // A gone container ends the run, and the golem says so. An unloaded one is paused: the results stay in the pouch until the chunk loads.
        CraftPlanning.TargetState state = CraftPlanning.stockState(level, golem, run.purpose(), run.result());
        if (state == CraftPlanning.TargetState.GONE) {
            golem.endCraftRun();
            golem.reportBlocker(GolemStatus.CONTAINER_UNREACHABLE);
            return Optional.empty();
        }

        // An automatic order's place was chosen when the run started, and its seal, role or room may have changed since: the results go to a place
        // that takes them now, or back to storage with the other leftovers
        Optional<Order> automatic = CraftPlanning.automaticOrder(level, golem, run.purpose());
        if (automatic.isPresent()) {
            Optional<CraftContainer> current = CraftPlanning.stockOf(level, golem, run.purpose());
            if (current.isPresent() && current.get().deposit() && current.get().admits(level, run.result())
                    && CraftPlanning.hasRoom(current.get(), run.result())) {
                return current.map(CraftContainer::pos);
            }

            Optional<CraftContainer> other = CraftPlanning.automaticPlace(level, golem, automatic.get(), run.result());
            if (other.isEmpty()) {
                golem.endCraftRun();
                return Optional.empty();
            }

            // The choice prefers a container with room: a full one means that every admitting one is full
            if (!CraftPlanning.hasRoom(other.get(), run.result())) {
                golem.reportBlocker(GolemStatus.STORAGE_FULL);
                return Optional.empty();
            }

            if (!other.get().key().equals(run.purpose().container())) {
                golem.setCraftRun(new CraftRun(run.stage(), new CraftPurpose.Order(automatic.get().id(), other.get().key()), run.recipe(), run.crafts()));
                golem.syncCraftClaim();
            }
            return Optional.of(other.get().pos());
        }

        // A full container keeps the run and its results in the pouch, and says so until it has room
        if (state == CraftPlanning.TargetState.FULL) {
            golem.reportBlocker(GolemStatus.STORAGE_FULL);
            return Optional.empty();
        }

        return CraftPlanning.stockOf(level, golem, run.purpose()).map(CraftContainer::pos);
    }

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        CraftRun run = golem.getCraftRun();
        if (run != null && CraftPlanning.toRecord(level, golem, run.purpose())) {
            return run.stage() == CraftStage.DELIVER && level.isLoaded(pos);
        }
        return run != null && run.stage() == CraftStage.DELIVER && level.isLoaded(pos)
                && CraftPlanning.stockOf(level, golem, run.purpose()).isPresent();
    }

    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        CraftRun run = golem.getCraftRun();
        if (run != null && CraftPlanning.toRecord(level, golem, run.purpose())) {
            applyDelivery(golem, CraftPlanning.deliverToRecord(level, golem, run));
            return;
        }

        Optional<CraftContainer> stock = run == null ? Optional.empty() : CraftPlanning.stockOf(level, golem, run.purpose());
        if (run == null || stock.isEmpty()) {
            return;
        }

        applyDelivery(golem, CraftPlanning.deliverRun(level, golem, run, stock.get()));
    }

    private void applyDelivery(GolemEntity golem, CraftPlanning.Delivery delivery) {
        if (delivery == CraftPlanning.Delivery.NO_ROOM) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_DELIVER_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
            golem.reportBlocker(GolemStatus.NO_ROOM);
        } else if (delivery == CraftPlanning.Delivery.SETTLING) {
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_DELIVER_COOLDOWN.value(), CraftPlanning.SETTLE_TICKS);
        }
    }

    /**
     * The stock container has no room for the results right now, so the golem waits and rescans later. A golem whose membership is still settling
     * rescans after a moment only.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
        CraftRun run = golem.getCraftRun();
        if (run != null && run.stage() == CraftStage.DELIVER) {
            int ticks = golem.membershipSettling() ? CraftPlanning.SETTLE_TICKS : CraftPlanning.COOLDOWN_TICKS;
            golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_DELIVER_COOLDOWN.value(), ticks);
        }
    }
}
