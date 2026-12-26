// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCrafts;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionFlow;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;

import java.util.Map;
import java.util.Optional;

/**
 * Makes the crafts of a production's steps. An idle golem with an empty pouch claims the crafts of a ready step at a free work mat, see
 * {@link ProductionCrafts#claim}. A golem that holds a claim then runs its work: it takes the inputs of its next crafts out of the silos, crafts one
 * craft at the mat, and puts the results back into a silo with room. When the work holds nothing more, it is finished, see {@link ProductionFlow#finishWork}.
 * <p>
 * Each step of the work is one run of this behaviour: one walk to a silo or the mat, and one interaction there.
 */
public class CraftForProduction extends MoveToAndInteract {

    public CraftForProduction() {
        super(Map.of(MemoryModuleTypeRegistry.CRAFT_PRODUCTION_WORK_COOLDOWN.value(), MemoryStatus.VALUE_ABSENT), 1.0F);
    }

    @Override
    protected GolemTask.TaskType taskType() {
        return GolemTask.TaskType.CRAFT;
    }

    @Override
    protected ItemStack displayItem(ServerLevel level, GolemEntity golem, BlockPos target) {
        return blockItem(level, target);
    }

    @Override
    protected BlockPos approachPos(ServerLevel level, GolemEntity golem, BlockPos target) {
        return ContainerAccess.standBeside(level, golem, target);
    }

    /**
     * A golem with work goes to where its work leads it next. An idle golem with an empty pouch claims crafts, and goes on with them at once.
     */
    @Override
    protected Optional<BlockPos> findTarget(ServerLevel level, GolemEntity golem) {
        if (!Productions.hasAnyProduction(level) || golem.getCraftRun() != null || golem.getLoad() != null) {
            return Optional.empty();
        }

        Optional<Production> own = ProductionFlow.productionOf(level, golem.getUUID());
        if (own.isEmpty()) {
            if (!golem.getPouch().isEmpty()) {
                return Optional.empty();
            }
            Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
            if (workshop.isEmpty() || ProductionCrafts.claim(level, golem, workshop.get())
                    .or(() -> ProductionCrafts.claimDelivery(level, golem, workshop.get())).isEmpty()) {
                return Optional.empty();
            }
            own = ProductionFlow.productionOf(level, golem.getUUID());
            if (own.isEmpty()) {
                return Optional.empty();
            }
        }

        Production production = own.get();
        Optional<Work> work = production.workOf(golem.getUUID());
        if (work.isEmpty()) {
            return Optional.empty();
        }
        if (ProductionFlow.done(work.get())) {
            ProductionFlow.finishWork(level, production, work.get());
            return Optional.empty();
        }
        // A step whose recipe no longer resolves cannot be made any more: the production ends, and the golem's pouch becomes leftovers
        if (ProductionFlow.picksOf(level, golem, production, work.get().step()).isEmpty()) {
            Productions.end(level, production.order());
            return Optional.empty();
        }
        // Results with no place and no silo room: the production ends, so the golem and its mat are free, see ProductionFlow#stranded
        if (ProductionFlow.stranded(level, golem, production)) {
            Productions.end(level, production.order());
            return Optional.empty();
        }
        return ProductionFlow.destinationOf(level, golem, production);
    }

    /**
     * A target is valid while the work still leads there: the silo or the mat the golem is walking to.
     */
    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        return ProductionFlow.productionOf(level, golem.getUUID())
                .flatMap(production -> ProductionFlow.destinationOf(level, golem, production))
                .map(pos::equals)
                .orElse(false);
    }

    /**
     * At a silo the golem puts its results in if it holds any, and takes the inputs it lacks otherwise. At the mat it makes one craft.
     */
    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        Optional<Production> own = ProductionFlow.productionOf(level, golem.getUUID());
        if (own.isEmpty()) {
            return;
        }

        Production production = own.get();
        Optional<Work> work = production.workOf(golem.getUUID());
        if (work.isEmpty()) {
            return;
        }
        // A delivery of the target has no crafts, and its mat is the silo it takes the target from: only a work with crafts left crafts at its mat
        if (work.get().crafts() > 0 && pos.equals(work.get().mat())) {
            ProductionFlow.craftOnce(level, golem, production);
        } else if (ProductionFlow.deliverTarget(level, golem, production, pos)) {
            return;
        } else if (!work.get().outputs().isEmpty()) {
            ProductionFlow.depositOutputs(level, golem, production, pos);
        } else {
            ProductionFlow.takeInputs(level, golem, production, pos);
        }
    }

    /**
     * A craft takes the time of a craft at the mat, see {@link CraftPlanning#CRAFT_TICKS}; the silos take the base work time.
     */
    @Override
    protected int breakTicks(ServerLevel level, GolemEntity golem, BlockPos target) {
        boolean mat = ProductionFlow.productionOf(level, golem.getUUID())
                .flatMap(production -> production.workOf(golem.getUUID()))
                .map(work -> work.crafts() > 0 && work.mat().equals(target))
                .orElse(false);
        return mat ? CraftPlanning.CRAFT_TICKS : this.baseWorkTicks();
    }

    /**
     * Nothing to walk to: the golem looks again after a short pause.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
        golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_PRODUCTION_WORK_COOLDOWN.value(), CraftPlanning.BLOCKED_RESCAN_TICKS);
    }
}
