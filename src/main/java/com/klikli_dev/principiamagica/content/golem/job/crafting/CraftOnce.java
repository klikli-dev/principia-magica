// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.MoveToAndInteract;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;
import com.klikli_dev.principiamagica.content.golem.workplace.WorkReservations;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCrafts;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.mat.WorkMatBlock;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.klikli_dev.principiamagica.registry.MemoryModuleTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Crafts one item of the run, sitting down on a work mat of the golem's workshop, or beside the stock container if no mat is free for it: a
 * single-step craft never waits for a mat. Each craft takes {@link CraftPlanning#CRAFT_TICKS} at full work speed. The golem sits with the craft
 * animation, which is the task's animation, see {@link com.klikli_dev.principiamagica.content.golem.entity.GolemAnimations}.
 * <p>
 * The golem keeps its mat reserved from craft to craft, see {@link WorkReservations}, so neither a production nor another golem takes it. It lets go
 * once the run is done with crafting or waits for something, and the reservation of a golem that is gone runs out.
 * <p>
 * When the pouch cannot craft, the run goes back to gathering. When the batch is done, it moves on to the deliver stage. When the stock container
 * is gone, the run ends and the pouch stays with the golem, to be returned to storage.
 */
public class CraftOnce extends MoveToAndInteract {

    /** The mat the golem holds, if it holds one. */
    private @Nullable BlockPos mat;

    public CraftOnce() {
        super(Map.of(MemoryModuleTypeRegistry.CRAFT_CRAFT_COOLDOWN.value(), MemoryStatus.VALUE_ABSENT), 1.0F);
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
        return this.mustStandOn(level, golem, target) ? target : ContainerAccess.standBeside(level, golem, target);
    }

    @Override
    protected boolean mustStandOn(ServerLevel level, GolemEntity golem, BlockPos target) {
        return isWorkMat(level, target) && ContainerAccess.isStandable(level, golem, target);
    }

    @Override
    protected @Nullable Vec3 seatLookPos(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return this.mustStandOn(level, golem, pos) ? WorkMatBlock.seatLookPos(level, pos) : null;
    }

    private static boolean isWorkMat(ServerLevel level, BlockPos target) {
        return level.getBlockState(target).is(BlockRegistry.WORK_MAT.get());
    }

    /**
     * A craft takes nothing from the container: the golem only sits beside it. The container is not reserved, so storage golems and other crafters
     * can use it while this golem crafts. A mat is reserved for longer than one run of this behaviour, see {@link #hold}.
     */
    @Override
    protected boolean reserveTarget() {
        return false;
    }

    @Override
    protected int breakTicks(ServerLevel level, GolemEntity golem, BlockPos target) {
        return CraftPlanning.CRAFT_TICKS;
    }

    @Override
    protected boolean sitsAt(ServerLevel level, GolemEntity golem, BlockPos target) {
        return true;
    }

    @Override
    protected boolean keepsSeatOnStop(ServerLevel level, GolemEntity golem, BlockPos pos) {
        CraftRun run = golem.getCraftRun();
        return run != null && run.stage() == CraftStage.CRAFT && run.crafts() > 0
                && !golem.getBrain().hasMemoryValue(MemoryModuleTypeRegistry.CRAFT_CRAFT_COOLDOWN.value())
                && this.canCraftOnce(level, golem, run)
                && this.isTargetValid(level, golem, pos);
    }

    @Override
    protected Optional<BlockPos> findTarget(ServerLevel level, GolemEntity golem) {
        CraftRun run = golem.getCraftRun();
        if (run == null || run.tablet().isEmpty() || run.stage() != CraftStage.CRAFT || run.crafts() <= 0 || !this.canCraftOnce(level, golem, run)) {
            return Optional.empty();
        }

        Optional<BlockPos> stock = CraftPlanning.stockOf(level, golem, run.purpose()).map(CraftContainer::pos);
        if (stock.isEmpty()) {
            return stock;
        }

        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isEmpty()) {
            // A lone crafting golem ALWAYS requires its linked work mat for bench recipes
            if (!golem.hasValidWorkMat(level)) {
                this.hold(level, golem, null);
                return Optional.empty();
            }
            BlockPos linkedMat = golem.getWorkstation();
            if (linkedMat == null || !isAvailable(level, golem, linkedMat)) {
                this.hold(level, golem, null);
                return Optional.empty();
            }
            this.hold(level, golem, linkedMat);
            return Optional.of(linkedMat);
        }

        Optional<BlockPos> seat = this.mat != null && ProductionCrafts.isFreeMat(level, workshop.get(), golem, this.mat)
                ? Optional.of(this.mat)
                : ProductionCrafts.freeMat(level, workshop.get(), golem);
        this.hold(level, golem, seat.orElse(null));
        // Bench recipes always require a free work mat
        return seat;
    }

    /**
     * Reserves the mat for the golem, and lets go of another one it held.
     */
    private void hold(ServerLevel level, GolemEntity golem, @Nullable BlockPos seat) {
        if (this.mat != null && !this.mat.equals(seat)) {
            WorkReservations.release(level, this.mat, golem.getUUID());
        }
        this.mat = seat;
        if (seat != null) {
            WorkReservations.tryReserve(level, seat, golem.getUUID(), RESERVATION_TICKS);
        }
    }

    /**
     * @return true if the pouch holds the ingredients of the next craft
     */
    private boolean canCraftOnce(ServerLevel level, GolemEntity golem, CraftRun run) {
        return CraftPlanning.shortfall(level, golem, run.withCrafts(1)).achievable() > 0;
    }

    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        CraftRun run = golem.getCraftRun();
        if (run == null || run.stage() != CraftStage.CRAFT || run.crafts() <= 0 || !level.isLoaded(pos)) {
            return false;
        }

        Optional<CraftContainer> stock = CraftPlanning.stockOf(level, golem, run.purpose());
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isEmpty()) {
            return stock.isPresent() && pos.equals(golem.getWorkstation()) && golem.hasValidWorkMat(level)
                    && isAvailable(level, golem, pos);
        }
        return stock.isPresent() && ProductionCrafts.isFreeMat(level, workshop.get(), golem, pos);
    }

    @Override
    protected void tick(ServerLevel level, GolemEntity golem, long timestamp) {
        if (this.mat != null) {
            WorkReservations.tryReserve(level, this.mat, golem.getUUID(), RESERVATION_TICKS);
        }
        super.tick(level, golem, timestamp);
    }

    /**
     * The golem keeps its mat for the next craft, and lets go of it if there is none now.
     */
    @Override
    protected void stop(ServerLevel level, GolemEntity golem, long timestamp) {
        super.stop(level, golem, timestamp);
        CraftRun run = golem.getCraftRun();
        if (run == null || run.stage() != CraftStage.CRAFT || run.crafts() <= 0
                || golem.getBrain().hasMemoryValue(MemoryModuleTypeRegistry.CRAFT_CRAFT_COOLDOWN.value())) {
            this.hold(level, golem, null);
        }
    }

    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        CraftRun run = golem.getCraftRun();
        if (run == null) {
            return;
        }

        switch (CraftPlanning.craftOnce(level, golem, run)) {
            case CRAFTED -> {
                int crafts = run.crafts() - 1;
                CraftStage stage = crafts == 0 ? CraftStage.DELIVER : CraftStage.CRAFT;
                golem.setCraftRun(run.withCrafts(crafts).withStage(stage));
            }
            case MISSING -> golem.setCraftRun(run.withStage(CraftStage.GATHER));
            case NO_ROOM -> {
                golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_CRAFT_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
                golem.reportBlocker(GolemStatus.NO_ROOM);
            }
            case RECIPE_GONE -> {
                golem.endCraftRun();
                golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_CRAFT_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
                golem.reportBlocker(GolemStatus.RECIPE_GONE);
            }
        }
    }

    /**
     * Nothing to craft at the moment. A finished batch moves to the deliver stage. A pouch that cannot craft sends the run back to gathering. A stock
     * container that is gone ends the run.
     */
    @Override
    protected void onNoTarget(ServerLevel level, GolemEntity golem) {
        this.hold(level, golem, null);
        CraftRun run = golem.getCraftRun();
        // A machine run is fed by FeedMachine, not crafted from the pouch
        if (run == null || run.tablet().isEmpty() || run.stage() != CraftStage.CRAFT) {
            return;
        }

        if (run.crafts() <= 0) {
            golem.setCraftRun(run.withStage(CraftStage.DELIVER));
            return;
        }

        switch (CraftPlanning.stockState(level, golem, run.purpose(), run.result())) {
            // Unloaded: the run keeps its pouch and its claim, and waits for the chunk to load
            case PAUSED -> {
            }
            // Full: the run waits until the container has room for the result
            case FULL -> golem.reportBlocker(GolemStatus.STORAGE_FULL);
            case GONE -> {
                golem.endCraftRun();
                golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_CRAFT_COOLDOWN.value(), CraftPlanning.COOLDOWN_TICKS);
                golem.reportBlocker(GolemStatus.CONTAINER_UNREACHABLE);
            }
            case PRESENT -> {
                Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
                if (workshop.isPresent()) {
                    boolean hasMat = workshop.get().parts().stream()
                            .anyMatch(part -> part.kind() == PartKind.MAT && level.isLoaded(part.pos())
                                    && level.getBlockState(part.pos()).is(BlockRegistry.WORK_MAT.get()));
                    golem.reportBlocker(hasMat ? GolemStatus.MAT_BUSY : GolemStatus.NO_MAT);
                } else {
                    if (!golem.hasValidWorkMat(level)) {
                        golem.reportBlocker(GolemStatus.NO_MAT);
                    } else if (golem.getWorkstation() != null && !isAvailable(level, golem, golem.getWorkstation())) {
                        golem.reportBlocker(GolemStatus.MAT_BUSY);
                    }
                }
                if (this.canCraftOnce(level, golem, run)) {
                    golem.getBrain().setMemory(MemoryModuleTypeRegistry.CRAFT_CRAFT_COOLDOWN.value(), CraftPlanning.BLOCKED_RESCAN_TICKS);
                } else {
                    golem.setCraftRun(run.withStage(CraftStage.GATHER));
                }
            }
        }
    }
}
