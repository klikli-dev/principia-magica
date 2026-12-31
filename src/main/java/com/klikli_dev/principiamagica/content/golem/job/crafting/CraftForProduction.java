// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCrafts;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionFlow;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionMachines;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveAccess;
import com.klikli_dev.principiamagica.content.golem.workshop.mat.WorkMatBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Production;
import com.klikli_dev.principiamagica.content.golem.workshop.production.Work;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Map;
import java.util.Optional;

/**
 * Makes the crafts of a production's steps. An idle golem with an empty pouch claims the crafts of a ready step at a free work mat, see
 * {@link ProductionCrafts#claim}. A golem that holds a claim then runs its work: it fetches the inputs of its next crafts into its pouch,
 * intermediates from the order's archive walls and raws straight from the linked supply containers of storage, crafts one craft at the mat, and
 * puts intermediates, surplus and stuck targets back into an archive wall with room. When the work holds nothing more, it is finished, see
 * {@link ProductionFlow#finishWork}.
 * <p>
 * A machine step goes the same way, with a machine in place of the mat: the golem feeds its inputs into the machine, and is free again. Once the
 * machine is done, an idle golem takes the results out of it and carries them as its work, see {@link ProductionMachines}. A finished machine comes
 * before a new claim.
 * <p>
 * Each step of the work is one run of this behaviour: one walk to a wall access spot, the mat or a machine, and one interaction there.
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
        if (ArchiveAccess.isAccessSpot(level, target)) {
            return ArchiveAccess.displayItem(level, target);
        }
        return blockItem(level, target);
    }

    @Override
    protected BlockPos approachPos(ServerLevel level, GolemEntity golem, BlockPos target) {
        if (ArchiveAccess.isAccessSpot(level, target)) {
            return target;
        }
        return this.mustStandOn(level, golem, target) ? target : ContainerAccess.standBeside(level, golem, target);
    }

    @Override
    protected boolean mustStandOn(ServerLevel level, GolemEntity golem, BlockPos target) {
        boolean stand = this.sitsAt(level, golem, target) || ArchiveAccess.isAccessSpot(level, target);
        return stand && ContainerAccess.isStandable(level, golem, target);
    }

    @Override
    protected @Nullable Vec3 seatLookPos(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return this.sitsAt(level, golem, pos) ? WorkMatBlock.seatLookPos(level, pos) : null;
    }

    /**
     * A golem with work goes to where its work leads it next. An idle golem with an empty pouch claims crafts, and goes on with them at once.
     */
    @Override
    protected Optional<BlockPos> findTarget(ServerLevel level, GolemEntity golem) {
        if (!Productions.hasAnyProduction(level) || golem.getCraftRun() != null) {
            return Optional.empty();
        }

        Optional<Production> own = ProductionFlow.productionOf(level, golem.getUUID());
        if (own.isEmpty()) {
            if (!golem.getPouch().isEmpty()) {
                return Optional.empty();
            }
            Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
            if (workshop.isEmpty()) {
                return Optional.empty();
            }
            Optional<BlockPos> finished = ProductionMachines.claimFinished(level, golem, workshop.get());
            if (finished.isPresent()) {
                golem.clearBlockers();
                return finished;
            }
            if (ProductionCrafts.claim(level, golem, workshop.get())
                    .or(() -> ProductionCrafts.claimDelivery(level, golem, workshop.get())).isEmpty()) {
                return Optional.empty();
            }
            own = ProductionFlow.productionOf(level, golem.getUUID());
            if (own.isEmpty()) {
                return Optional.empty();
            }
        }

        golem.clearBlockers();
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
        if (work.get().crafts() > 0 && ProductionFlow.picksOf(level, golem, production, work.get().step()).isEmpty()) {
            Productions.end(level, production.order());
            return Optional.empty();
        }
        // A claimed machine that cannot be fed any more: the claim is given up, and the inputs go back to an archive
        if (work.get().crafts() > 0 && ProductionMachines.machineStep(production, work.get())
                && !ProductionMachines.feedable(level, golem, production, work.get())) {
            ProductionMachines.giveUp(level, golem, production, work.get());
            return Optional.empty();
        }
        // Results with no place and no archive room: the production ends, so the golem and its mat are free, see ProductionFlow#stranded
        if (ProductionFlow.stranded(level, golem, production)) {
            Productions.end(level, production.order());
            return Optional.empty();
        }
        return ProductionFlow.destinationOf(level, golem, production);
    }

    /**
     * The destination is worked out again when the production changes, and else only now and then.
     */
    @Override
    protected int checkTicks() {
        return LOOK_TICKS;
    }

    @Override
    protected @Nullable Object checkKey(ServerLevel level, GolemEntity golem) {
        return ProductionFlow.productionOf(level, golem.getUUID()).orElse(null);
    }

    /**
     * A target is valid while the work still leads there: the archive or the mat the golem is walking to.
     */
    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        Optional<Production> own = ProductionFlow.productionOf(level, golem.getUUID());
        if (own.isEmpty()) {
            return ProductionMachines.finishedAt(level, golem, pos);
        }
        return ProductionFlow.destinationOf(level, golem, own.get()).map(pos::equals).orElse(false);
    }

    /**
     * At an archive the golem puts its results in if it holds any, and takes the intermediates it lacks otherwise; at a supply container it fetches
     * missing raws. At the mat it makes one craft, at a claimed machine it feeds it, and at a finished machine it takes the results.
     */
    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        Optional<Production> own = ProductionFlow.productionOf(level, golem.getUUID());
        if (own.isEmpty()) {
            ProductionMachines.collect(level, golem, pos);
            return;
        }

        golem.clearBlockers();
        Production production = own.get();
        Optional<Work> work = production.workOf(golem.getUUID());
        if (work.isEmpty()) {
            return;
        }
        // A delivery of the target has no crafts, and its mat is the archive it takes the target from: only a work with crafts left crafts at its mat
        if (work.get().crafts() > 0 && pos.equals(work.get().mat())) {
            if (ProductionMachines.machineStep(production, work.get())) {
                ProductionMachines.feed(level, golem, production, work.get());
            } else {
                ProductionFlow.craftOnce(level, golem, production);
            }
        } else if (ProductionFlow.deliverTarget(level, golem, production, pos)) {
            return;
        } else if (!work.get().outputs().isEmpty()) {
            ProductionFlow.depositOutputs(level, golem, production, pos);
        } else if (work.get().crafts() == 0 && !work.get().raws().isEmpty()) {
            ProductionFlow.returnRawsAt(level, golem, production, pos);
            Optional<Production> current = Productions.of(level, production.order());
            Optional<Work> updated = current.flatMap(found -> found.workOf(golem.getUUID()));
            if (current.isPresent() && updated.isPresent() && ProductionFlow.done(updated.get())) {
                ProductionFlow.finishWork(level, current.get(), updated.get());
            }
        } else {
            ProductionFlow.fetchInputs(level, golem, production, pos);
        }
    }

    /**
     * A craft takes the time of a craft at the mat, see {@link CraftPlanning#CRAFT_TICKS}; the archives take the base work time.
     */
    @Override
    protected int breakTicks(ServerLevel level, GolemEntity golem, BlockPos target) {
        return isCraftingAt(level, golem, target) ? CraftPlanning.CRAFT_TICKS : this.baseWorkTicks();
    }

    @Override
    protected boolean sitsAt(ServerLevel level, GolemEntity golem, BlockPos target) {
        return isCraftingAt(level, golem, target) && level.getBlockState(target).is(BlockRegistry.WORK_MAT.get());
    }

    @Override
    protected boolean keepsSeatOnStop(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return ProductionFlow.productionOf(level, golem.getUUID())
                .filter(production -> isCraftingAt(level, golem, pos))
                .flatMap(production -> ProductionFlow.destinationOf(level, golem, production))
                .map(pos::equals)
                .orElse(false);
    }

    private static boolean isCraftingAt(ServerLevel level, GolemEntity golem, BlockPos target) {
        return ProductionFlow.productionOf(level, golem.getUUID())
                .flatMap(production -> production.workOf(golem.getUUID())
                        .filter(work -> !ProductionMachines.machineStep(production, work)))
                .map(work -> work.crafts() > 0 && work.mat().equals(target))
                .orElse(false);
    }

    /**
     * A finished machine is reserved for a golem on its way only: one that gave up, or was told to do something else, holds none.
     */
    @Override
    protected void stop(ServerLevel level, GolemEntity golem, long timestamp) {
        super.stop(level, golem, timestamp);
        if (!ProductionCrafts.working(level, golem.getUUID())) {
            MachineBatches.releaseReservations(golem.getUUID());
        }
    }

    /**
     * Nothing to walk to: the golem looks again after a short pause.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
        golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_PRODUCTION_WORK_COOLDOWN.value(), CraftPlanning.BLOCKED_RESCAN_TICKS);
    }
}
