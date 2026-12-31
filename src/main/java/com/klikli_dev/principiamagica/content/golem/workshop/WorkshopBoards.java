// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.item.StylusActions;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.GroupKind;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveStructure;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlockEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.board.SavedBoardLinks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * The server side of a workshop's board: creating the workshop, connecting and disconnecting golems with the stylus, linking parts, and ending the
 * workshop when the board is broken. Every operation says what it did, so the stylus can answer with the right sound and message, and nothing here
 * loads a chunk.
 * <p>
 * Connecting: each crafting golem joins or leaves the board's workshop individually. A golem that joins discards its own container links and
 * workstation link (never merged into the board), keeps its carried items, and releases any machine batch it owned, its items staying in the machine.
 * Leaving a board leaves the golem with no container links.
 */
public final class WorkshopBoards {

    /**
     * What a connect or disconnect click did.
     */
    public enum ConnectResult {
        /** The golem joined the board's workshop. */
        CONNECTED,
        /** The golem joined the board's workshop and its own container links or workstation link were discarded. */
        CONNECTED_DISCARDED,
        /** The golem left the board's workshop and now has no chests. */
        DISCONNECTED,
        /** The player does not own the golem, or the workshop belongs to another player. Nothing changed. */
        NOT_OWNER,
        /** The golem is in another dimension than the board. Nothing changed. */
        OTHER_DIMENSION,
        /** The golem's container links belong to another dimension, so they cannot be used here. Nothing changed. */
        LINKS_OTHER_DIMENSION,
        /** The golem is no crafting golem, so it cannot join a workshop. Nothing changed. */
        NOT_CRAFTER,
        /** The golem already belongs to another board's workshop. Nothing changed. */
        TWO_BOARDS,
        /** The workshop already has the maximum number of member golems. Nothing changed. */
        FULL
    }

    /**
     * What a part click did.
     */
    public enum PartResult {
        /** The part is now linked to the workshop. */
        LINKED,
        /** The part is no longer linked. */
        UNLINKED,
        /** The selected golem or board is not part of a workshop here. */
        NOT_IN_WORKSHOP,
        /** The player does not own the workshop's golems or board. */
        NOT_OWNER,
        /** The board is in another dimension than the level. */
        OTHER_DIMENSION,
        /** The part is further from the board than the configured range. */
        OUT_OF_RANGE,
        /** The clicked block is not a kind of workshop part. */
        NOT_A_PART,
        /** The workshop links its maximum number of parts already. */
        FULL,
        /** The machine is linked to another workshop of this dimension. A machine has one workshop; unlink it there first. */
        LINKED_ELSEWHERE,
        /** An unformed archive wall needs a filled rectangle of at least 2 by 2 to form. */
        ARCHIVE_NEEDS_RECTANGLE,
        /** An unformed archive wall needs exactly one index block. */
        ARCHIVE_ONLY_ONE_INDEX,
        /** An unformed archive wall is wider than 5 or taller than 4 blocks. */
        ARCHIVE_TOO_LARGE
    }

    private WorkshopBoards() {
    }

    /**
     * @return the workshop of the board at the position, if the board belongs to one. The board's block entity holds the id; the saved
     * workshop is found by its board position otherwise. Never loads a chunk.
     */
    public static Optional<Workshop> at(ServerLevel level, BlockPos board) {
        if (!level.hasChunkAt(board)) {
            return Optional.empty();
        }

        Workshops workshops = Workshops.of(level);
        if (level.getBlockEntity(board) instanceof OrderBoardBlockEntity entity && entity.workshop().isPresent()) {
            Optional<Workshop> byId = workshops.get(entity.workshop().get());
            if (byId.isPresent()) {
                return byId;
            }
        }

        return workshops.byBoard(GlobalPos.of(level.dimension(), board));
    }

    /**
     * @return the workshop of the board, created with no golems if the board has none yet
     */
    public static Workshop open(ServerLevel level, BlockPos board) {
        Optional<Workshop> existing = at(level, board);
        if (existing.isPresent()) {
            return existing.get();
        }

        Workshop created = Workshop.empty(UUID.randomUUID()).withBoard(Optional.of(GlobalPos.of(level.dimension(), board)));
        Workshops.of(level).put(created);
        setBoardWorkshop(level, board, created.id());
        return created;
    }

    private static void setBoardWorkshop(ServerLevel level, BlockPos board, UUID workshop) {
        if (level.hasChunkAt(board) && level.getBlockEntity(board) instanceof OrderBoardBlockEntity entity) {
            entity.setWorkshop(Optional.of(workshop));
        }
    }

    /**
     * Ends a workshop, as its board is broken: its order runs end, its loaded golems lose the workshop and have no chests, and its orders and parts
     * are dropped with it. Golems that are not loaded lose the workshop and have no chests when they next load.
     */
    public static void dissolve(ServerLevel level, UUID workshopId) {
        WorkshopRecipes.invalidate(workshopId);
        Workshops workshops = Workshops.of(level);
        Optional<Workshop> found = workshops.get(workshopId);
        if (found.isEmpty()) {
            return;
        }

        List<GolemEntity> golems = OrderAccounting.loadedGolems(level, found.get());
        // The records of the workshop outlive it: they are completed, and the player takes them at any order board, see DeliveryRecords.abandon
        DeliveryRecords.abandon(level, workshopId);
        // The productions go with the workshop: nothing is left to return their items, which stay in their archives
        Productions.dissolveOf(level, workshopId);
        for (GolemEntity golem : golems) {
            golem.leaveWorkshopWithoutSync();
        }
        workshops.remove(workshopId);
        endOrderRuns(level, golems);
        WorkshopSelection.sync(level, workshopId);
    }

    /**
     * Ends the order runs of the golems that are no longer in a workshop. Stock runs are left alone.
     */
    private static void endOrderRuns(ServerLevel level, List<GolemEntity> golems) {
        for (GolemEntity golem : golems) {
            CraftPlanning.endIfOrderGone(level, golem);
        }
    }

    /**
     * Connects an individual crafting golem to the board's workshop, or disconnects it when it already belongs to this workshop.
     * Joining discards the golem's own container links and workstation link (never merged into the board), keeps its carried items, and releases any
     * machine batch it owned. Leaving leaves the golem with no chests and keeps its carried items.
     *
     * @return what the click did; anything but {@link ConnectResult#CONNECTED}, {@link ConnectResult#CONNECTED_DISCARDED} and
     * {@link ConnectResult#DISCONNECTED} changed nothing
     */
    public static ConnectResult connect(ServerPlayer player, ServerLevel level, BlockPos board, GolemEntity golem) {
        if (!player.getUUID().equals(golem.getOwnerUUID())) {
            return ConnectResult.NOT_OWNER;
        }

        if (!golem.level().dimension().equals(level.dimension())) {
            return ConnectResult.OTHER_DIMENSION;
        }

        if (!golem.linksActive()) {
            return ConnectResult.LINKS_OTHER_DIMENSION;
        }

        if (!golem.groupKind().equals(Optional.of(GroupKind.CRAFTING))) {
            return ConnectResult.NOT_CRAFTER;
        }

        Workshop workshop = open(level, board);
        WorkshopRecipes.invalidate(workshop.id());
        if (workshop.owner().isPresent() && !workshop.owner().get().equals(player.getUUID())) {
            return ConnectResult.NOT_OWNER;
        }

        if (golem.workshop().equals(Optional.of(workshop.id()))) {
            golem.leaveWorkshop();
            endOrderRuns(level, List.of(golem));
            return ConnectResult.DISCONNECTED;
        }

        if (golem.workshop().isPresent()) {
            return ConnectResult.TWO_BOARDS;
        }

        if (workshop.members().size() >= Workshop.MAX_MEMBERS) {
            return ConnectResult.FULL;
        }

        boolean hadOwnLinks = golem.resolvedWorkplace(level).map(place -> !place.links().isEmpty()).orElse(false)
                || golem.getWorkstation() != null;

        Workshops.of(level).put(workshop.withOwner(workshop.owner().or(() -> Optional.of(player.getUUID()))));
        golem.attachWorkshop(workshop.id());
        return hadOwnLinks ? ConnectResult.CONNECTED_DISCARDED : ConnectResult.CONNECTED;
    }

    /**
     * Links or unlinks a part for a selected golem of the workshop, or for the board itself. The part must be in the board's dimension, within the
     * configured range, and of a workshop part kind to be linked; a linked part can always be unlinked. Only the owner may change the links.
     *
     * @param selected the golem selected on the stylus, or null if the board is selected
     */
    public static PartResult togglePart(ServerPlayer player, ServerLevel level, BlockPos board, BlockPos clicked, @Nullable GolemEntity selected) {
        // An archive's upper half is linked through its lower half, so both halves link and unlink the same part
        BlockPos part = WorkshopParts.linkPosition(level, clicked);
        Optional<Workshop> found = at(level, board);
        if (found.isEmpty()) {
            return PartResult.NOT_IN_WORKSHOP;
        }

        Workshop workshop = found.get();
        WorkshopRecipes.invalidate(workshop.id());
        if (workshop.board().isEmpty() || !workshop.board().get().dimension().equals(level.dimension())) {
            return PartResult.OTHER_DIMENSION;
        }

        if (selected != null) {
            if (!player.getUUID().equals(selected.getOwnerUUID())) {
                return PartResult.NOT_OWNER;
            }
            if (!selected.workshop().equals(Optional.of(workshop.id()))) {
                return PartResult.NOT_IN_WORKSHOP;
            }
        } else if (workshop.owner().isEmpty() || !workshop.owner().get().equals(player.getUUID())) {
            return PartResult.NOT_OWNER;
        }

        if (!WorkshopParts.inRange(board, part)) {
            if (workshop.partAt(part).isPresent()) {
                return unlink(level, workshop, part);
            }
            // An archive click resolves to its index when formed; an unformed block uses the clicked position
            Optional<ArchiveStructure.Reason> problem = WorkshopParts.archiveProblem(level, clicked);
            if (problem.isPresent()) {
                return archiveResult(problem.get());
            }
            return PartResult.OUT_OF_RANGE;
        }

        Optional<ArchiveStructure.Reason> archiveProblem = WorkshopParts.archiveProblem(level, clicked);
        if (archiveProblem.isPresent() && workshop.partAt(part).isEmpty()) {
            return archiveResult(archiveProblem.get());
        }

        if (workshop.partAt(part).isPresent()) {
            return unlink(level, workshop, part);
        }

        // Without a golem the click selects the workshop, so only the board may mark a block that no machine tag names
        Optional<PartKind> kind = WorkshopParts.kindOf(level, part, selected == null);
        if (kind.isEmpty()) {
            return PartResult.NOT_A_PART;
        }

        if (workshop.parts().size() >= Workshop.MAX_PARTS) {
            return PartResult.FULL;
        }

        if ((kind.get() == PartKind.MACHINE || kind.get() == PartKind.ARCHIVE) && linkedToAnotherWorkshop(level, workshop, part)) {
            return PartResult.LINKED_ELSEWHERE;
        }

        List<WorkshopPart> parts = new ArrayList<>(workshop.parts());
        Workshop updated = workshop;
        if (kind.get() == PartKind.MACHINE) {
            // A marked machine is never a container: its container link, if the workshop had one, goes
            updated = updated.withLinks(updated.links().stream().filter(link -> !link.pos().equals(part)).toList());
            parts.add(new WorkshopPart(part.immutable(), PartKind.MACHINE, Optional.of(newMachine(level, updated, part))));
        } else {
            parts.add(new WorkshopPart(part.immutable(), kind.get()));
        }
        Workshops.of(level).put(updated.withParts(parts));
        return PartResult.LINKED;
    }

    private static PartResult archiveResult(ArchiveStructure.Reason reason) {
        return switch (reason) {
            case TOO_LARGE -> PartResult.ARCHIVE_TOO_LARGE;
            case ONLY_ONE_INDEX -> PartResult.ARCHIVE_ONLY_ONE_INDEX;
            case NEEDS_RECTANGLE, NONE -> PartResult.ARCHIVE_NEEDS_RECTANGLE;
        };
    }

    /**
     * @return whether another workshop of the level links a part at the position, so a machine would have two workshops
     */
    private static boolean linkedToAnotherWorkshop(ServerLevel level, @Nullable Workshop workshop, BlockPos part) {
        return Workshops.of(level).all().stream()
                .filter(other -> workshop == null || !other.id().equals(workshop.id()))
                .anyMatch(other -> other.partAt(part).isPresent() && other.board().isPresent()
                        && other.board().get().dimension().equals(level.dimension()));
    }

    /**
     * The machine a position is linked as: the block's kind with the sides of the last machine of its kind in the workshop, so a
     * new machine of a kind takes the setup the player gave the last one. Without such a machine the block's vanilla layout, see {@link Machine#of}.
     */
    private static Machine newMachine(ServerLevel level, Workshop workshop, BlockPos part) {
        Identifier kind = BuiltInRegistries.BLOCK.getKey(level.getBlockState(part).getBlock());
        Optional<Machine> last = workshop.parts().stream()
                .filter(linked -> linked.kind() == PartKind.MACHINE)
                .map(linked -> linked.machine().orElse(null))
                .filter(machine -> machine != null && machine.block().equals(kind))
                .reduce((first, second) -> second);
        return last.map(machine -> new Machine(kind, machine.sides())).orElseGet(() -> Machine.of(kind));
    }

    /**
     * Whether the workshop holds a container link at the position. Used so the stylus can say that marking the machine replaced a container link.
     */
    public static boolean hasContainerLink(ServerLevel level, Workshop workshop, @Nullable GolemEntity golem, BlockPos part) {
        return workshop.linkAt(part).isPresent();
    }

    /**
     * Cycles or removes a container link on the workshop itself (when the board is selected on the stylus).
     */
    public enum LinkResult {
        /** The container link was set to a role. */
        SET,
        /** The container link was removed. */
        REMOVED,
        /** The player does not own the workshop. */
        NOT_OWNER,
        /** The board is in another dimension. */
        OTHER_DIMENSION,
        /** The container is out of range of the board. */
        OUT_OF_RANGE,
        /** The block is not a container or cannot be accessed. */
        NOT_A_CONTAINER,
        /** The workshop already has the maximum number of container links. */
        FULL
    }

    public static record ContainerToggleOutcome(LinkResult result, @Nullable ContainerRole role) {
    }

    public static ContainerToggleOutcome toggleContainer(ServerPlayer player, ServerLevel level, Workshop workshop, BlockPos pos,
                                                         @Nullable Direction face, boolean remove) {
        if (workshop.board().isEmpty() || !workshop.board().get().dimension().equals(level.dimension())) {
            return new ContainerToggleOutcome(LinkResult.OTHER_DIMENSION, null);
        }
        if (workshop.owner().isEmpty() || !workshop.owner().get().equals(player.getUUID())) {
            return new ContainerToggleOutcome(LinkResult.NOT_OWNER, null);
        }

        boolean linked = workshop.linkAt(pos).isPresent();
        if (remove) {
            if (!linked) {
                return new ContainerToggleOutcome(LinkResult.NOT_A_CONTAINER, null);
            }
            Workplace current = Workplace.EMPTY.withLinks(workshop.links());
            Optional<Workplace> updated = StylusActions.removeLink(current, pos);
            if (updated.isPresent()) {
                Workshops.of(level).setLinks(workshop.id(), updated.get().links());
                WorkshopSelection.sync(level, workshop.id());
                return new ContainerToggleOutcome(LinkResult.REMOVED, null);
            }
            return new ContainerToggleOutcome(LinkResult.NOT_A_CONTAINER, null);
        }

        if (!linked) {
            if (!WorkshopParts.inRange(workshop.board().get().pos(), pos)) {
                return new ContainerToggleOutcome(LinkResult.OUT_OF_RANGE, null);
            }
            if (!ContainerAccess.hasItemCapability(level, pos)) {
                return new ContainerToggleOutcome(LinkResult.NOT_A_CONTAINER, null);
            }
            if (workshop.links().size() >= Workshop.MAX_LINKS) {
                return new ContainerToggleOutcome(LinkResult.FULL, null);
            }
        }

        Direction side = linked ? null : ContainerAccess.usableSide(level, pos, face);
        if (!linked && side == null) {
            return new ContainerToggleOutcome(LinkResult.NOT_A_CONTAINER, null);
        }

        Workplace current = Workplace.EMPTY.withLinks(workshop.links());
        Workplace updated = StylusActions.cycleLink(current, pos, side, List.of(ContainerRole.BOTH, ContainerRole.SUPPLY, ContainerRole.DEPOSIT));
        Workshops.of(level).setLinks(workshop.id(), updated.links());
        WorkshopSelection.sync(level, workshop.id());
        Optional<ContainerRole> role = updated.links().stream().filter(link -> link.pos().equals(pos)).map(ContainerLink::role).findFirst();
        return role.map(found -> new ContainerToggleOutcome(LinkResult.SET, found))
                .orElseGet(() -> new ContainerToggleOutcome(LinkResult.REMOVED, null));
    }

    private static PartResult unlink(ServerLevel level, Workshop workshop, BlockPos part) {
        List<WorkshopPart> parts = workshop.parts().stream().filter(linked -> !linked.pos().equals(part)).toList();
        Workshops.of(level).put(workshop.withParts(parts));
        return PartResult.UNLINKED;
    }

    /**
     * What restoring a broken board item's saved links did.
     */
    public enum RestoreOutcome {
        /** Links were evaluated and valid ones restored to the new workshop. */
        RESTORED,
        /** Placed by someone other than the original owner; got an empty board. */
        NOT_OWNER,
        /** The saved links token was already consumed (duplicated/creative copy); got an empty board. */
        ALREADY_USED,
        /** The original board's workshop still exists (e.g. simulated drop); got an empty board. */
        STILL_EXISTS,
        /** Placed in another dimension; 0 links restored. */
        OTHER_DIMENSION
    }

    public record RestoreResult(RestoreOutcome outcome, int restored, int skipped) {
    }

    /**
     * Counts how many saved container links and parts would be valid and in range if the board were placed at {@code board}.
     * Used by {@link com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlockItem#place} to refuse placement when nothing can be
     * restored so the player does not lose their saved links.
     */
    public static int countRestorable(ServerLevel level, BlockPos board, SavedBoardLinks saved) {
        if (!saved.dimension().equals(level.dimension())) {
            return 0;
        }
        int count = 0;
        Set<BlockPos> seenLinks = new HashSet<>();
        for (ContainerLink link : saved.links()) {
            if (seenLinks.size() < Workshop.MAX_LINKS
                    && WorkshopParts.inRange(board, link.pos())
                    && level.isLoaded(link.pos())
                    && ContainerAccess.hasItemCapability(level, link.pos())
                    && seenLinks.add(link.pos())) {
                count++;
            }
        }
        Set<BlockPos> seenParts = new HashSet<>();
        for (WorkshopPart part : saved.parts()) {
            if (seenParts.size() >= Workshop.MAX_PARTS || !WorkshopParts.inRange(board, part.pos()) || !level.isLoaded(part.pos())) {
                continue;
            }
            BlockPos pos = WorkshopParts.linkPosition(level, part.pos());
            if (!seenParts.add(pos)) {
                continue;
            }
            boolean valid;
            if (part.kind() == PartKind.MACHINE) {
                valid = part.machine().isPresent()
                        && MachineBatches.blockStands(level, pos, part.machine().get())
                        && !linkedToAnotherWorkshop(level, null, pos);
            } else {
                valid = WorkshopParts.kindOf(level, pos, true).equals(Optional.of(part.kind()));
            }
            if (valid) {
                count++;
            }
        }
        return count;
    }

    /**
     * Restores saved links, parts, and settings from a broken order board item into a newly placed board. Validates owner, that the original
     * workshop no longer exists, one-time token (preventing creative copies from duplicating links), dimension, range, and block validity.
     */
    public static RestoreResult restore(ServerPlayer player, ServerLevel level, BlockPos board, SavedBoardLinks saved) {
        if (saved.owner().isEmpty() || !saved.owner().get().equals(player.getUUID())) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.workshop.board_restore_other_owner"));
            return new RestoreResult(RestoreOutcome.NOT_OWNER, 0, saved.totalCount());
        }

        if (Workshops.of(level).get(saved.token()).isPresent()) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.workshop.board_restore_still_exists"));
            return new RestoreResult(RestoreOutcome.STILL_EXISTS, 0, saved.totalCount());
        }

        if (!Workshops.of(level).claimBoardToken(saved.token())) {
            player.sendOverlayMessage(Component.translatable("message.principiamagica.workshop.board_restore_already_used"));
            return new RestoreResult(RestoreOutcome.ALREADY_USED, 0, saved.totalCount());
        }

        if (!saved.dimension().equals(level.dimension())) {
            int skipped = saved.totalCount();
            player.sendOverlayMessage(Component.translatable("message.principiamagica.workshop.board_restore_other_dimension", skipped));
            return new RestoreResult(RestoreOutcome.OTHER_DIMENSION, 0, skipped);
        }

        Workshop workshop = open(level, board).withOwner(Optional.of(player.getUUID()));
        int restored = 0;
        int skipped = 0;

        List<ContainerLink> restoredLinks = new ArrayList<>();
        Set<BlockPos> seenLinks = new HashSet<>();
        for (ContainerLink link : saved.links()) {
            if (restoredLinks.size() < Workshop.MAX_LINKS
                    && WorkshopParts.inRange(board, link.pos())
                    && level.isLoaded(link.pos())
                    && ContainerAccess.hasItemCapability(level, link.pos())
                    && seenLinks.add(link.pos())) {
                restoredLinks.add(link);
                restored++;
            } else {
                skipped++;
            }
        }

        List<WorkshopPart> restoredParts = new ArrayList<>();
        Set<BlockPos> seenParts = new HashSet<>();
        for (WorkshopPart part : saved.parts()) {
            if (restoredParts.size() >= Workshop.MAX_PARTS || !WorkshopParts.inRange(board, part.pos()) || !level.isLoaded(part.pos())) {
                skipped++;
                continue;
            }
            BlockPos pos = WorkshopParts.linkPosition(level, part.pos());
            if (!seenParts.add(pos)) {
                skipped++;
                continue;
            }
            boolean valid;
            if (part.kind() == PartKind.MACHINE) {
                valid = part.machine().isPresent()
                        && MachineBatches.blockStands(level, pos, part.machine().get())
                        && !linkedToAnotherWorkshop(level, workshop, pos);
            } else {
                valid = WorkshopParts.kindOf(level, pos, true).equals(Optional.of(part.kind()));
            }
            if (valid) {
                restoredParts.add(part);
                restored++;
            } else {
                skipped++;
            }
        }

        WorkshopSettings settings = saved.settings();
        if (settings.delivery().isPresent() && !seenLinks.contains(settings.delivery().get())) {
            settings = settings.withDelivery(Optional.empty());
        }
        if (settings.pickup().isPresent() && !seenLinks.contains(settings.pickup().get())) {
            settings = settings.withPickup(Optional.empty());
        }

        Workshop updated = new Workshop(workshop.id(), workshop.board(), restoredLinks, List.of(), restoredParts, workshop.orders(),
                workshop.stock(), workshop.stockTargets(), workshop.finished(), settings, workshop.owner(), workshop.research(),
                saved.hadArchive());
        Workshops.of(level).put(updated);
        player.sendOverlayMessage(Component.translatable("message.principiamagica.workshop.board_restored", restored, skipped));
        return new RestoreResult(RestoreOutcome.RESTORED, restored, skipped);
    }

    /**
     * @return the workshop with a board that the crafting golem belongs to, if any.
     */
    public static Optional<Workshop> boardWorkshopOf(ServerLevel level, GolemEntity golem) {
        return golem.workshop()
                .flatMap(id -> Workshops.of(level).get(id))
                .filter(workshop -> workshop.board().isPresent());
    }

    /**
     * @return whether the block at the position counts as a part for the stylus: a linked position, or a block of a linkable type such as a tablet
     * shelf or an allowed machine. An unlinked machine block is only a candidate; whether it is a part depends on the golem's workshop, see
     * {@link com.klikli_dev.principiamagica.content.golem.item.StylusWorkshopInteraction}.
     */
    public static boolean isPartPosition(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) {
            return false;
        }

        BlockState state = level.getBlockState(pos);
        return WorkshopParts.isLinkableType(state) || ContainerAccess.isWorkshopPart(level, pos);
    }
}
