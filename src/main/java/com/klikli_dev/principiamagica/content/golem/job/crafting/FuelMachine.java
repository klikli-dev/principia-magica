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
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineFuel;
import com.klikli_dev.principiamagica.content.golem.workshop.ProductionCrafts;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Productions;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Keeps a machine at its fuel target. A golem claims a machine with a fuel target that is short of fuel, takes the fuel it needs from a linked
 * container's surplus, and puts it into the machine's fuel sides, see {@link MachineFuel}. The claim lasts until the machine holds its target, or
 * the storage has no fuel to give, or the target is gone. Then the fuel the golem still holds is a leftover, and goes back to storage, see
 * {@link ReturnLeftovers}.
 * <p>
 * A golem that carries fuel for a claim starts no run, see {@link GatherIngredients}, so the fuel is never counted among a run's ingredients. The fuel
 * is not an ingredient for any order: the pool of the runs is the pouch and the containers' surplus, and the fuel is neither.
 * <p>
 * There are two of these behaviours in the job. The one with {@code waitingOnly} comes before the collecting and the crafts, and claims a machine only
 * when a batch of it waits for fuel: a batch that cannot burn gets its fuel first. The other comes last, and keeps every machine at its target, once each
 * machine has its share of the storage's fuel, see {@link #goal}.
 */
public class FuelMachine extends MoveToAndInteract {

    private final boolean waitingOnly;

    /**
     * @param waitingOnly true to claim only the machines whose batch waits for fuel, see the class
     */
    public FuelMachine(boolean waitingOnly) {
        super(Map.of(), 1.0F);
        this.waitingOnly = waitingOnly;
    }

    @Override
    protected GolemTask.TaskType taskType() {
        return GolemTask.TaskType.GATHER;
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
     * The next step of the golem's claim, if it has one: the storage the fuel comes from, or the machine the golem brings it to. Without a claim, a
     * machine that needs fuel and that the storage can supply is claimed now.
     */
    @Override
    protected Optional<BlockPos> findTarget(ServerLevel level, GolemEntity golem) {
        if (golem.getLoad() != null) {
            // A golem carrying a production's raw items only delivers them, see CollectForProduction
            return Optional.empty();
        }
        Optional<GlobalPos> carried = MachineFuel.claimOf(golem.getUUID());
        if (carried.isPresent()) {
            Optional<BlockPos> next = this.next(level, golem, carried.get());
            if (next.isEmpty()) {
                MachineFuel.release(golem.getUUID());
            }
            return next;
        }

        if (!looks(level, golem)) {
            return Optional.empty();
        }
        return WorkshopBoards.boardWorkshopOf(level, golem).flatMap(workshop -> this.claim(level, golem, workshop));
    }

    @Override
    protected int checkTicks() {
        return LOOK_TICKS;
    }

    /**
     * @return the storage container the fuel comes from, after the claim of the first machine that needs fuel and that the storage can supply
     */
    private Optional<BlockPos> claim(ServerLevel level, GolemEntity golem, Workshop workshop) {
        // A golem with a run or with leftovers brings no fuel: the items in its pouch are the run's ingredients, and the leftovers go back first
        boolean free = golem.getCraftRun() == null && golem.getPouch().isEmpty() && !ProductionCrafts.working(golem);
        // A golem that is busy claims nothing: only for a batch that waits for fuel does it end its run, see below
        if (!free && !this.waitingOnly) {
            return Optional.empty();
        }
        for (WorkshopPart part : workshop.parts()) {
            if (part.kind() != PartKind.MACHINE || part.machine().isEmpty() || part.machine().get().fuel().isEmpty()) {
                continue;
            }

            BlockPos pos = part.pos();
            Machine machine = part.machine().get();
            Machine.Fuel fuel = machine.fuel().get();
            GlobalPos key = GlobalPos.of(level.dimension(), pos);
            if (!level.isLoaded(pos) || !MachineBatches.blockStands(level, pos, machine) || MachineFuel.claimedByOther(level, key, golem.getUUID())) {
                continue;
            }

            int held = MachineFuel.fuelIn(level, pos, machine, fuel);
            boolean waiting = Workshops.of(level).batchAt(key).isPresent() && held == 0;
            if (goal(level, golem, workshop, pos, fuel) - held <= 0 || (this.waitingOnly && !waiting) || !takesFuel(level, pos, machine, fuel)) {
                continue;
            }

            if (!free) {
                // The run that waits for this very machine, whose batch waits for fuel, gives way: it ends, its pouch goes back to storage, and the
                // claim comes once the golem is free. Otherwise the golem keeps its run and brings no fuel.
                if (this.waitingOnly && waiting && waitsFor(golem.getCraftRun(), machine, pos)) {
                    golem.endCraftRun();
                    MachineBatches.release(golem.getUUID());
                    golem.syncCraftClaim();
                    return Optional.empty();
                }
                continue;
            }

            Optional<StorageContainer> source = nearestWithFuel(level, golem, fuel);
            if (source.isPresent()) {
                MachineFuel.claim(level, pos, golem.getUUID());
                return source.map(StorageContainer::pos);
            }
        }
        return Optional.empty();
    }

    /**
     * @return true if the run is at its feed stage for a machine of the machine's block, at the machine's position if the recipe is tied to one
     */
    private static boolean waitsFor(CraftRun run, Machine machine, BlockPos pos) {
        return run != null && run.stage() == CraftStage.CRAFT && run.crafts() > 0 && run.recipe() instanceof MachineRecipe recipe
                && recipe.block().equals(machine.block()) && recipe.tied().map(pos::equals).orElse(true);
    }

    /**
     * @return the next step of the claim: the machine if the golem holds fuel for it, otherwise the storage container that has the fuel. Empty if the
     * claim is over: the machine is gone, or holds its target, or the storage has no fuel for it.
     */
    private Optional<BlockPos> next(ServerLevel level, GolemEntity golem, GlobalPos claim) {
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isEmpty() || !claim.dimension().equals(level.dimension())) {
            return Optional.empty();
        }

        BlockPos machinePos = claim.pos();
        Optional<Machine> found = workshop.get().partAt(machinePos).flatMap(WorkshopPart::machine);
        if (found.isEmpty() || found.get().fuel().isEmpty() || !level.isLoaded(machinePos) || !MachineBatches.blockStands(level, machinePos, found.get())) {
            return Optional.empty();
        }

        Machine machine = found.get();
        Machine.Fuel fuel = machine.fuel().get();
        int held = MachineFuel.fuelIn(level, machinePos, machine, fuel);
        int pouched = golem.getPouch().count(fuel::matches);
        if (goal(level, golem, workshop.get(), machinePos, fuel) - held <= 0 || !takesFuel(level, machinePos, machine, fuel)) {
            return Optional.empty();
        }

        if (pouched > 0) {
            return Optional.of(machinePos);
        }
        return nearestWithFuel(level, golem, fuel).map(container -> container.pos());
    }

    /**
     * @return true if the machine takes the fuel now, see {@link MachineFuel#takes}, and did not refuse it as its contents are
     */
    private static boolean takesFuel(ServerLevel level, BlockPos pos, Machine machine, Machine.Fuel fuel) {
        return MachineFuel.takes(level, pos, machine, fuel) && !MachineFuel.refused(level, pos, machine, fuel);
    }

    /**
     * @return the nearest linked container that holds fuel beyond its own stock target
     */
    private static Optional<StorageContainer> nearestWithFuel(ServerLevel level, GolemEntity golem, Machine.Fuel fuel) {
        return Productions.linkedContainers(level, golem).stream()
                .filter(container -> canGiveFuel(level, container, fuel))
                .min(Comparator.comparingDouble(container -> container.pos().distSqr(golem.blockPosition())));
    }

    private static boolean canGiveFuel(ServerLevel level, StorageContainer container, Machine.Fuel fuel) {
        for (int slot = 0; slot < container.handler().size(); slot++) {
            ItemStack stack = container.handler().getResource(slot).toStack();
            if (fuel.matches(stack) && CraftPlanning.takeable(level, container, stack) > 0) {
                return true;
            }
        }
        return false;
    }

    /**
     * The fuel the machine should hold now. While a machine of the workshop that can take fuel now holds less than its share, no machine is filled past
     * its share: the storage's fuel is spread first, and only then is each machine filled to its target. The share is the fuel the storage can give,
     * divided by the machines still short of their target, at least one. So a scarce fuel does not all go to the first machine.
     *
     * @return the fuel the machine should hold, at most its target
     */
    private static int goal(ServerLevel level, GolemEntity golem, Workshop workshop, BlockPos pos, Machine.Fuel fuel) {
        record Need(int held, int amount) {
        }

        List<Need> needs = new ArrayList<>();
        for (WorkshopPart part : workshop.parts()) {
            if (part.kind() != PartKind.MACHINE || part.machine().isEmpty() || part.machine().get().fuel().isEmpty()) {
                continue;
            }
            Machine other = part.machine().get();
            Machine.Fuel otherFuel = other.fuel().get();
            BlockPos otherPos = part.pos();
            boolean reachable = otherFuel.item().equals(fuel.item()) && level.isLoaded(otherPos) && MachineBatches.blockStands(level, otherPos, other)
                    && !MachineFuel.claimedByOther(level, GlobalPos.of(level.dimension(), otherPos), golem.getUUID())
                    && takesFuel(level, otherPos, other, otherFuel);
            if (reachable) {
                needs.add(new Need(MachineFuel.fuelIn(level, otherPos, other, otherFuel), otherFuel.amount()));
            }
        }

        long shortMachines = needs.stream().filter(need -> need.held() < need.amount()).count();
        int share = Math.max(1, availableFuel(level, golem, fuel) / (int) Math.max(1, shortMachines));
        boolean someBelowShare = needs.stream().anyMatch(need -> need.held() < Math.min(need.amount(), share));
        return someBelowShare ? Math.min(fuel.amount(), share) : fuel.amount();
    }

    /**
     * @return the fuel the golem's linked storage can give for the fuel: what can be taken from its containers, see {@link CraftPlanning#takeable}
     */
    private static int availableFuel(ServerLevel level, GolemEntity golem, Machine.Fuel fuel) {
        int total = 0;
        for (StorageContainer container : Productions.linkedContainers(level, golem)) {
            for (int slot = 0; slot < container.handler().size(); slot++) {
                ItemStack stack = container.handler().getResource(slot).toStack();
                if (fuel.matches(stack)) {
                    total += CraftPlanning.takeable(level, container, stack);
                }
            }
        }
        return total;
    }

    /**
     * @return true if the golem can still bring fuel: the claim's machine is valid for the golem's next step, see {@link #next}
     */
    @Override
    protected boolean isTargetValid(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return MachineFuel.claimOf(golem.getUUID())
                .flatMap(claim -> this.next(level, golem, claim))
                .filter(pos::equals)
                .isPresent();
    }

    /**
     * Either takes the fuel from the storage into the pouch, or puts the pouch's fuel into the claimed machine. The fuel is never more than the machine's
     * target: the pouch takes what the machine still needs beyond the fuel the golem holds.
     */
    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        Optional<GlobalPos> claim = MachineFuel.claimOf(golem.getUUID());
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (claim.isEmpty() || workshop.isEmpty()) {
            return;
        }

        BlockPos machinePos = claim.get().pos();
        Optional<Machine> found = workshop.get().partAt(machinePos).flatMap(WorkshopPart::machine);
        if (found.isEmpty() || found.get().fuel().isEmpty()) {
            MachineFuel.release(golem.getUUID());
            return;
        }

        Machine machine = found.get();
        Machine.Fuel fuel = machine.fuel().get();
        if (pos.equals(machinePos)) {
            // The machine takes what it still needs, and the claim ends once it holds its target or the pouch has no fuel left
            int target = goal(level, golem, workshop.get(), machinePos, fuel);
            int need = target - MachineFuel.fuelIn(level, machinePos, machine, fuel);
            boolean hadFuel = golem.getPouch().count(fuel::matches) > 0;
            int inserted = MachineFuel.insert(level, machinePos, machine, fuel, need, golem.getPouch());
            if (inserted == 0 && hadFuel && need > 0) {
                // The machine took none of the fuel the golem holds: it refuses it until its contents change, and the claim ends
                MachineFuel.refuse(level, machinePos, machine, fuel);
            }
            boolean pouchEmpty = golem.getPouch().count(fuel::matches) == 0;
            if (inserted == 0 || pouchEmpty || target - MachineFuel.fuelIn(level, machinePos, machine, fuel) <= 0) {
                MachineFuel.release(golem.getUUID());
            }
            return;
        }

        Optional<StorageContainer> container = golem.getWorkplace(level)
                .flatMap(workplace -> CraftPlanning.linked(level, workplace).stream().filter(linked -> linked.pos().equals(pos)).findFirst());
        if (container.isEmpty()) {
            MachineFuel.release(golem.getUUID());
            return;
        }

        // The storage gives only its surplus, and the pouch takes no more than the machine still needs beyond the fuel the golem holds
        int target = goal(level, golem, workshop.get(), machinePos, fuel);
        int need = target - MachineFuel.fuelIn(level, machinePos, machine, fuel) - golem.getPouch().count(fuel::matches);
        int moved = CraftPlanning.gatherFrom(level, container.get(), fuel::matches, stack -> Math.max(0, need), golem.getPouch());
        if (moved == 0) {
            // The container gave nothing after all: the claim ends, and the golem is free for other work
            MachineFuel.release(golem.getUUID());
        }
    }
}
