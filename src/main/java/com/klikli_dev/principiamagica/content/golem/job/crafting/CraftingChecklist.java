// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.entity.GolemStatus;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workshop.Machine;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineBatches;
import com.klikli_dev.principiamagica.content.golem.workshop.PartKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopParts;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopRecipes;
import com.klikli_dev.principiamagica.content.golem.workshop.mat.WorkMatBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The single shared definition of a crafting golem's setup checklist, used by both {@link CraftingJob#setupProblem}
 * and the crafting golem's Job tab so status and checklist can never contradict each other.
 * <p>
 * For a lone golem (not on an order board), all four entries (recipe, supply, deposit, workstation) are required.
 * For a board golem, the entries describe what the workshop lacks; a mat is only required if a bench recipe exists,
 * and a machine is only required if a machine recipe exists.
 */
public record CraftingChecklist(boolean inWorkshop, List<Entry> entries) {

    public enum Kind {
        RECIPE,
        SUPPLY,
        DEPOSIT,
        WORKSTATION
    }

    public enum State {
        DONE,
        MISSING,
        RECIPE_GONE,
        WRONG_KIND,
        UNLOADED,
        NOT_REQUIRED
    }

    public record Entry(
            Kind kind,
            State state,
            Optional<Identifier> expectedMachine,
            boolean needsMat,
            boolean needsMachine
    ) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Entry> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT.map(i -> Kind.values()[i], Kind::ordinal), Entry::kind,
                ByteBufCodecs.VAR_INT.map(i -> State.values()[i], State::ordinal), Entry::state,
                ByteBufCodecs.optional(Identifier.STREAM_CODEC), Entry::expectedMachine,
                ByteBufCodecs.BOOL, Entry::needsMat,
                ByteBufCodecs.BOOL, Entry::needsMachine,
                Entry::new);

        public boolean isOpen() {
            return this.state != State.DONE && this.state != State.NOT_REQUIRED;
        }

        public boolean isDone() {
            return this.state == State.DONE;
        }

        public boolean isProblemSeverity() {
            return switch (this.kind) {
                case SUPPLY, DEPOSIT -> this.state == State.MISSING || this.state == State.UNLOADED;
                case RECIPE -> this.state == State.RECIPE_GONE;
                case WORKSTATION -> false;
            };
        }

        /**
         * Returns the {@link GolemStatus} implied by this entry, or empty if done / not required.
         */
        public Optional<GolemStatus> status() {
            if (!this.isOpen()) {
                return Optional.empty();
            }
            return switch (this.kind) {
                case RECIPE -> Optional.of(switch (this.state) {
                    case RECIPE_GONE -> GolemStatus.RECIPE_GONE;
                    case UNLOADED -> GolemStatus.CONTAINER_UNREACHABLE;
                    default -> GolemStatus.NO_RECIPE;
                });
                case SUPPLY -> Optional.of(this.state == State.UNLOADED ? GolemStatus.CONTAINER_UNREACHABLE : GolemStatus.NO_SUPPLY);
                case DEPOSIT -> Optional.of(this.state == State.UNLOADED ? GolemStatus.CONTAINER_UNREACHABLE : GolemStatus.NO_DEPOSIT);
                case WORKSTATION -> {
                    if (this.state == State.UNLOADED) {
                        yield Optional.of(GolemStatus.CONTAINER_UNREACHABLE);
                    }
                    yield Optional.of(this.needsMachine ? GolemStatus.NO_MACHINE : GolemStatus.NO_MAT);
                }
            };
        }

        /**
         * Translates this entry to the full player-facing sentence for the checklist tooltip.
         */
        public Component message(boolean inWorkshop) {
            return this.message(inWorkshop, "");
        }

        /**
         * Translates this entry to a short label that always fits the checklist row, for the GUI.
         */
        public Component shortMessage(boolean inWorkshop) {
            return this.message(inWorkshop, ".short");
        }

        private Component message(boolean inWorkshop, String suffix) {
            String prefix = inWorkshop ? "gui.principiamagica.golem.checklist.board." : "gui.principiamagica.golem.checklist.";
            return switch (this.kind) {
                case RECIPE -> switch (this.state) {
                    case DONE, NOT_REQUIRED -> Component.translatable(prefix + "recipe.done" + suffix);
                    case RECIPE_GONE -> Component.translatable(prefix + "recipe.gone" + suffix);
                    case UNLOADED -> Component.translatable(prefix + "recipe.unloaded" + suffix);
                    default -> Component.translatable(prefix + "recipe.missing" + suffix);
                };
                case SUPPLY -> switch (this.state) {
                    case DONE, NOT_REQUIRED -> Component.translatable(prefix + "supply.done" + suffix);
                    case UNLOADED -> Component.translatable(prefix + "supply.unloaded" + suffix);
                    default -> Component.translatable(prefix + "supply.missing" + suffix);
                };
                case DEPOSIT -> switch (this.state) {
                    case DONE, NOT_REQUIRED -> Component.translatable(prefix + "deposit.done" + suffix);
                    case UNLOADED -> Component.translatable(prefix + "deposit.unloaded" + suffix);
                    default -> Component.translatable(prefix + "deposit.missing" + suffix);
                };
                case WORKSTATION -> workstationMessage(prefix, suffix);
            };
        }

        private Component workstationMessage(String prefix, String suffix) {
            return switch (this.state) {
                case DONE, NOT_REQUIRED -> Component.translatable(prefix + "workstation.done" + suffix);
                case UNLOADED -> Component.translatable(prefix + "workstation.unloaded" + suffix);
                case WRONG_KIND -> {
                    if (this.needsMachine && this.expectedMachine.isPresent()) {
                        yield Component.translatable(prefix + "workstation.wrong_machine" + suffix, machineName(this.expectedMachine.get()));
                    }
                    if (this.needsMat) {
                        yield Component.translatable(prefix + "workstation.wrong_mat" + suffix);
                    }
                    yield Component.translatable(prefix + "workstation.wrong_generic" + suffix);
                }
                default -> {
                    if (this.needsMachine && this.expectedMachine.isPresent()) {
                        yield Component.translatable(prefix + "workstation.missing_machine" + suffix, machineName(this.expectedMachine.get()));
                    }
                    if (this.needsMat) {
                        yield Component.translatable(prefix + "workstation.missing_mat" + suffix);
                    }
                    yield Component.translatable(prefix + "workstation.missing" + suffix);
                }
            };
        }

        private static Component machineName(Identifier id) {
            Block block = BuiltInRegistries.BLOCK.getValue(id);
            return block.getName();
        }
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, CraftingChecklist> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, CraftingChecklist::inWorkshop,
            Entry.STREAM_CODEC.apply(ByteBufCodecs.list()), CraftingChecklist::entries,
            CraftingChecklist::new);

    public boolean allDone() {
        for (Entry entry : this.entries) {
            if (entry.isOpen()) {
                return false;
            }
        }
        return true;
    }

    public List<Entry> openEntries() {
        List<Entry> open = new ArrayList<>();
        for (Entry entry : this.entries) {
            if (entry.isOpen()) {
                open.add(entry);
            }
        }
        return open;
    }

    public List<Entry> visibleEntries() {
        List<Entry> visible = new ArrayList<>();
        for (Entry entry : this.entries) {
            if (entry.state() != State.NOT_REQUIRED) {
                visible.add(entry);
            }
        }
        return visible;
    }

    public Optional<Entry> entry(Kind kind) {
        for (Entry entry : this.entries) {
            if (entry.kind() == kind) {
                return Optional.of(entry);
            }
        }
        return Optional.empty();
    }

    /**
     * Returns the first setup problem implied by this checklist, matching the exact order of the entries:
     * recipe, supply, deposit, workstation.
     */
    public Optional<GolemStatus> setupProblem() {
        for (Entry entry : this.entries) {
            Optional<GolemStatus> status = entry.status();
            if (status.isPresent()) {
                return status;
            }
        }
        return Optional.empty();
    }

    /**
     * Evaluates the crafting checklist for the given golem on the server.
     * Never loads chunks.
     */
    public static CraftingChecklist evaluate(ServerLevel level, GolemEntity golem) {
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        boolean inWorkshop = workshop.isPresent();
        List<ContainerLink> links = golem.getWorkplace(level).map(Workplace::links).orElse(List.of());

        Entry recipe = evaluateRecipe(level, golem, workshop);
        Entry supply = evaluateContainer(level, links, true);
        Entry deposit = evaluateContainer(level, links, false);
        Entry workstation = inWorkshop
                ? evaluateBoardWorkstation(level, workshop.get())
                : evaluateLoneWorkstation(level, golem);

        return new CraftingChecklist(inWorkshop, List.of(recipe, supply, deposit, workstation));
    }

    private static Entry evaluateRecipe(ServerLevel level, GolemEntity golem, Optional<Workshop> workshop) {
        CraftRun run = golem.getCraftRun();
        if (run == null) {
            if (!WorkshopRecipes.sourcesFor(level, golem).isEmpty()) {
                return new Entry(Kind.RECIPE, State.DONE, Optional.empty(), false, false);
            }
            if (WorkshopRecipes.hasAnyTablet(level, golem)) {
                return new Entry(Kind.RECIPE, State.RECIPE_GONE, Optional.empty(), false, false);
            }
            if (workshop.isPresent() && hasUnloadedShelf(level, workshop.get())) {
                return new Entry(Kind.RECIPE, State.UNLOADED, Optional.empty(), false, false);
            }
            return new Entry(Kind.RECIPE, State.MISSING, Optional.empty(), false, false);
        }

        if (run.tablet().isPresent()) {
            TabletRecipe tablet = run.tablet().get();
            if (tablet.isBlankPattern() || tablet.recipe().isEmpty()) {
                return new Entry(Kind.RECIPE, State.MISSING, Optional.empty(), false, false);
            }
            if (TabletRecipes.stillResolves(level, tablet).isEmpty()) {
                return new Entry(Kind.RECIPE, State.RECIPE_GONE, Optional.empty(), false, false);
            }
        }
        return new Entry(Kind.RECIPE, State.DONE, Optional.empty(), false, false);
    }

    private static boolean hasUnloadedShelf(ServerLevel level, Workshop workshop) {
        for (WorkshopPart part : workshop.parts()) {
            if (part.kind() == PartKind.SHELF && !level.isLoaded(part.pos())) {
                return true;
            }
        }
        return false;
    }

    private static Entry evaluateContainer(ServerLevel level, List<ContainerLink> links, boolean supply) {
        Kind kind = supply ? Kind.SUPPLY : Kind.DEPOSIT;
        boolean any = false;
        boolean anyLoaded = false;
        for (ContainerLink link : links) {
            boolean matches = supply ? link.role().canSupply() : link.role().canDeposit();
            if (!matches) {
                continue;
            }
            any = true;
            if (level.isLoaded(link.pos())) {
                anyLoaded = true;
                break;
            }
        }
        if (!any) {
            return new Entry(kind, State.MISSING, Optional.empty(), false, false);
        }
        if (!anyLoaded) {
            return new Entry(kind, State.UNLOADED, Optional.empty(), false, false);
        }
        return new Entry(kind, State.DONE, Optional.empty(), false, false);
    }

    private static Entry evaluateLoneWorkstation(ServerLevel level, GolemEntity golem) {
        Optional<WorkshopRecipes.Source> ownSource = WorkshopRecipes.sourcesFor(level, golem).stream()
                .filter(source -> source.recipe().golemRuns())
                .findFirst();
        BlockPos pos = golem.getWorkstation();

        if (ownSource.isPresent() && ownSource.get().recipe() instanceof MachineRecipe machine) {
            Identifier expected = machine.block();
            if (pos == null || !golem.linksActive()) {
                return new Entry(Kind.WORKSTATION, State.MISSING, Optional.of(expected), false, true);
            }
            if (!level.isLoaded(pos)) {
                return new Entry(Kind.WORKSTATION, State.UNLOADED, Optional.of(expected), false, true);
            }
            if (MachineBatches.blockStands(level, pos, Machine.of(expected))) {
                return new Entry(Kind.WORKSTATION, State.DONE, Optional.of(expected), false, true);
            }
            return new Entry(Kind.WORKSTATION, State.WRONG_KIND, Optional.of(expected), false, true);
        }

        if (ownSource.isPresent() && ownSource.get().recipe() instanceof TabletRecipe) {
            if (pos == null || !golem.linksActive()) {
                return new Entry(Kind.WORKSTATION, State.MISSING, Optional.empty(), true, false);
            }
            if (!level.isLoaded(pos)) {
                return new Entry(Kind.WORKSTATION, State.UNLOADED, Optional.empty(), true, false);
            }
            if (level.getBlockState(pos).getBlock() instanceof WorkMatBlock) {
                return new Entry(Kind.WORKSTATION, State.DONE, Optional.empty(), true, false);
            }
            return new Entry(Kind.WORKSTATION, State.WRONG_KIND, Optional.empty(), true, false);
        }

        // No valid recipe yet: a mat or machine is still always required on the checklist for a lone golem.
        if (pos == null || !golem.linksActive()) {
            return new Entry(Kind.WORKSTATION, State.MISSING, Optional.empty(), false, false);
        }
        if (!level.isLoaded(pos)) {
            return new Entry(Kind.WORKSTATION, State.UNLOADED, Optional.empty(), false, false);
        }
        if (level.getBlockState(pos).getBlock() instanceof WorkMatBlock || WorkshopParts.canBeMachine(level, pos)) {
            return new Entry(Kind.WORKSTATION, State.DONE, Optional.empty(), false, false);
        }
        return new Entry(Kind.WORKSTATION, State.WRONG_KIND, Optional.empty(), false, false);
    }

    private static Entry evaluateBoardWorkstation(ServerLevel level, Workshop workshop) {
        boolean needsMat = false;
        Set<Identifier> requiredMachines = new LinkedHashSet<>();
        for (WorkshopRecipes.Source source : WorkshopRecipes.pool(level, workshop)) {
            if (!source.recipe().golemRuns()) {
                continue;
            }
            if (source.recipe() instanceof MachineRecipe machine) {
                requiredMachines.add(machine.block());
            } else if (source.recipe() instanceof TabletRecipe) {
                needsMat = true;
            }
        }
        boolean needsMachine = !requiredMachines.isEmpty();

        if (!needsMat && !needsMachine) {
            return new Entry(Kind.WORKSTATION, State.NOT_REQUIRED, Optional.empty(), false, false);
        }

        if (needsMat) {
            boolean hasLoadedMat = false;
            boolean hasUnloadedMat = false;
            for (WorkshopPart part : workshop.parts()) {
                if (part.kind() != PartKind.MAT) {
                    continue;
                }
                if (!level.isLoaded(part.pos())) {
                    hasUnloadedMat = true;
                    continue;
                }
                if (level.getBlockState(part.pos()).getBlock() instanceof WorkMatBlock) {
                    hasLoadedMat = true;
                    break;
                }
            }
            if (!hasLoadedMat) {
                State state = hasUnloadedMat ? State.UNLOADED : State.MISSING;
                return new Entry(Kind.WORKSTATION, state, Optional.empty(), true, false);
            }
        }

        if (needsMachine) {
            boolean hasUnloadedMachine = false;
            boolean hasAnyLoadedMachine = false;
            for (WorkshopPart part : workshop.parts()) {
                if (part.kind() != PartKind.MACHINE) {
                    continue;
                }
                if (!level.isLoaded(part.pos())) {
                    hasUnloadedMachine = true;
                } else {
                    hasAnyLoadedMachine = true;
                }
            }
            for (Identifier blockId : requiredMachines) {
                Machine machine = Machine.of(blockId);
                boolean matched = false;
                for (WorkshopPart part : workshop.parts()) {
                    if (part.kind() != PartKind.MACHINE || !level.isLoaded(part.pos())) {
                        continue;
                    }
                    if (MachineBatches.blockStands(level, part.pos(), machine)) {
                        matched = true;
                        break;
                    }
                }
                if (!matched) {
                    State state = hasUnloadedMachine ? State.UNLOADED : (hasAnyLoadedMachine ? State.WRONG_KIND : State.MISSING);
                    return new Entry(Kind.WORKSTATION, state, Optional.of(blockId), false, true);
                }
            }
        }

        return new Entry(Kind.WORKSTATION, State.DONE, Optional.empty(), needsMat, needsMachine);
    }
}
