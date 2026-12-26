// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.job.crafting.CraftPlanning;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerLink;
import com.klikli_dev.principiamagica.content.golem.workplace.Workplace;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorageActions;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.GroupKind;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.SharedStorages;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The server side of a workshop's board: creating the workshop, connecting and disconnecting golems with the stylus, linking parts, and ending the
 * workshop when the board is broken. Every operation says what it did, so the stylus can answer with the right sound and message, and nothing here
 * loads a chunk.
 * <p>
 * Connecting: a golem's whole sharing group joins the board's storage. A group without a board joins a board's workshop; two groups that each have
 * a board are never merged. A group can only be moved if every golem of it is loaded, as their membership is saved with each golem.
 */
public final class WorkshopBoards {

    /**
     * What a connect or disconnect click did.
     */
    public enum ConnectResult {
        /** The golem's group joined the board's workshop. */
        CONNECTED,
        /** The group left the board's workshop. */
        DISCONNECTED,
        /** The player does not own the golem, or the workshop belongs to another player. Nothing changed. */
        NOT_OWNER,
        /** The golem is in another dimension than the board. Nothing changed. */
        OTHER_DIMENSION,
        /** The golem's container links belong to another dimension, so they cannot be used here. Nothing changed. */
        LINKS_OTHER_DIMENSION,
        /** The golem is no crafting golem, so it cannot join a workshop. Nothing changed. */
        NOT_CRAFTER,
        /** The golem's group already belongs to another board's workshop. Nothing changed. */
        TWO_BOARDS,
        /** The golem's group has golems that are not loaded, so their membership cannot be moved. Nothing changed. */
        UNLOADED_GROUP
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
        LINKED_ELSEWHERE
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
     * Ends a workshop, as its board is broken: its runs end and its golems leave the storage, its orders and parts are dropped with it. The
     * golems that are not loaded keep their id, and fall back to their own copy of the links, as with any unknown storage.
     */
    public static void dissolve(ServerLevel level, UUID workshopId) {
        WorkshopRecipes.invalidate(workshopId);
        Workshops workshops = Workshops.of(level);
        Optional<Workshop> found = workshops.get(workshopId);
        if (found.isEmpty()) {
            return;
        }

        // The golems keep their sharing: only the workshop goes. Its order runs end with it, its stock runs go on.
        List<GolemEntity> golems = OrderAccounting.loadedGolems(level, found.get());
        // The records of the workshop outlive it: they are completed, and the player takes them at any order board, see DeliveryRecords.abandon
        DeliveryRecords.abandon(level, workshopId);
        // The productions go with the workshop: nothing is left to return their items, which stay in their silos
        Productions.dissolveOf(level, workshopId);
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
     * The storage of the workshop, if it still exists. A storage that lost its last golem is gone, though the workshop keeps its id.
     */
    public static Optional<UUID> liveStorage(ServerLevel level, Workshop workshop) {
        return workshop.storage().filter(storage -> SharedStorages.of(level).contains(storage));
    }

    /**
     * Connects a golem's sharing group to the board's workshop, or disconnects the workshop's group when the golem is in it. The player must own the
     * golem, and the workshop if it has an owner. An unshared golem gets the storage of the workshop, or a storage of its own.
     *
     * @return what the click did; anything but {@link ConnectResult#CONNECTED} and {@link ConnectResult#DISCONNECTED} changed nothing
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

        Optional<UUID> live = liveStorage(level, workshop);
        if (live.isPresent() && golem.sharedStorage().equals(live)) {
            // Only the tie between the workshop and the storage is cut: the golems keep sharing, and the order runs of the workshop end
            List<GolemEntity> golems = OrderAccounting.loadedGolems(level, workshop);
            Workshops.of(level).put(workshop.withStorage(Optional.empty()));
            endOrderRuns(level, golems);
            return ConnectResult.DISCONNECTED;
        }

        Optional<UUID> own = golem.sharedStorage();
        if (own.isPresent() && Workshops.of(level).byStorage(own.get()).filter(other -> !other.id().equals(workshop.id())).isPresent()) {
            return ConnectResult.TWO_BOARDS;
        }

        Workshop joined;
        if (live.isEmpty()) {
            joined = joinWithoutLiveStorage(level, workshop, golem);
        } else {
            ConnectResult refused = joinLiveStorage(level, live.get(), golem);
            if (refused != null) {
                return refused;
            }
            joined = workshop.withStorage(live);
        }

        Workshops.of(level).put(joined.withOwner(joined.owner().or(() -> Optional.of(player.getUUID()))));
        return ConnectResult.CONNECTED;
    }

    /**
     * The workshop has no live storage: the golem's own group becomes the workshop's group, or the golem starts one under the workshop's id.
     */
    private static Workshop joinWithoutLiveStorage(ServerLevel level, Workshop workshop, GolemEntity golem) {
        if (golem.sharedStorage().isPresent()) {
            return workshop.withStorage(golem.sharedStorage());
        }

        UUID storage = workshop.storage().orElseGet(UUID::randomUUID);
        List<ContainerLink> links = golem.resolvedWorkplace(level).orElse(Workplace.EMPTY).links();
        SharedStorages.of(level).create(storage, level.dimension(), links, golem.getUUID());
        golem.attachSharedStorage(storage, links);
        return workshop.withStorage(Optional.of(storage));
    }

    /**
     * The workshop has a live storage: the golem's own group, if any, moves into it, with the links of both merged, and the golem's own storage is
     * deleted. Nothing changes if a golem of the group is not loaded.
     *
     * @return null if the golem joined, or the reason it could not
     */
    @Nullable
    private static ConnectResult joinLiveStorage(ServerLevel level, UUID storage, GolemEntity golem) {
        SharedStorages data = SharedStorages.of(level);
        List<ContainerLink> winning = data.links(storage).orElse(List.of());

        if (golem.sharedStorage().isEmpty()) {
            List<ContainerLink> merged = SharedStorageActions.merge(winning, golem.resolvedWorkplace(level).orElse(Workplace.EMPTY).links());
            data.setLinks(storage, merged);
            golem.attachSharedStorage(storage, merged);
            return null;
        }

        UUID own = golem.sharedStorage().get();
        List<GolemEntity> group = new ArrayList<>();
        for (UUID member : data.members(own)) {
            if (!(level.getEntity(member) instanceof GolemEntity loaded)) {
                return ConnectResult.UNLOADED_GROUP;
            }
            group.add(loaded);
        }

        List<ContainerLink> merged = SharedStorageActions.merge(winning, data.links(own).orElse(List.of()));
        data.setLinks(storage, merged);
        for (GolemEntity member : group) {
            member.attachSharedStorage(storage, merged);
        }
        data.dissolve(own);
        return null;
    }

    /**
     * Links or unlinks a part for a selected golem of the workshop, or for the board itself. The part must be in the board's dimension, within the
     * configured range, and of a workshop part kind to be linked; a linked part can always be unlinked. Only the owner may change the links.
     *
     * @param selected the golem selected on the stylus, or null if the board is selected
     */
    public static PartResult togglePart(ServerPlayer player, ServerLevel level, BlockPos board, BlockPos clicked, @Nullable GolemEntity selected) {
        // A silo's upper half is linked through its lower half, so both halves link and unlink the same part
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
            if (liveStorage(level, workshop).isEmpty() || !selected.sharedStorage().equals(liveStorage(level, workshop))) {
                return PartResult.NOT_IN_WORKSHOP;
            }
        } else if (workshop.owner().isEmpty() || !workshop.owner().get().equals(player.getUUID())) {
            return PartResult.NOT_OWNER;
        }

        if (!WorkshopParts.inRange(board, part)) {
            return workshop.partAt(part).isPresent() ? unlink(level, workshop, part) : PartResult.OUT_OF_RANGE;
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

        if (kind.get() == PartKind.MACHINE && linkedToAnotherWorkshop(level, workshop, part)) {
            return PartResult.LINKED_ELSEWHERE;
        }

        List<WorkshopPart> parts = new ArrayList<>(workshop.parts());
        if (kind.get() == PartKind.MACHINE) {
            // A marked machine is never a container: its container link, if the golems had one, goes
            removeContainerLink(level, workshop, selected, part);
            parts.add(new WorkshopPart(part.immutable(), PartKind.MACHINE, Optional.of(newMachine(level, workshop, part))));
        } else {
            parts.add(new WorkshopPart(part.immutable(), kind.get()));
        }
        Workshops.of(level).put(workshop.withParts(parts));
        return PartResult.LINKED;
    }

    /**
     * @return whether another workshop of the level links a part at the position, so a machine would have two workshops
     */
    private static boolean linkedToAnotherWorkshop(ServerLevel level, Workshop workshop, BlockPos part) {
        return Workshops.of(level).all().stream()
                .filter(other -> !other.id().equals(workshop.id()))
                .anyMatch(other -> other.partAt(part).isPresent() && other.board().isPresent()
                        && other.board().get().dimension().equals(level.dimension()));
    }

    /**
     * The machine a position is linked as: the block's kind with the sides and the fuel target of the last machine of its kind in the workshop, so a
     * new machine of a kind takes the setup the player gave the last one. Without such a machine the block's vanilla layout, see {@link Machine#of}.
     */
    private static Machine newMachine(ServerLevel level, Workshop workshop, BlockPos part) {
        Identifier kind = BuiltInRegistries.BLOCK.getKey(level.getBlockState(part).getBlock());
        Optional<Machine> last = workshop.parts().stream()
                .filter(linked -> linked.kind() == PartKind.MACHINE)
                .map(linked -> linked.machine().orElse(null))
                .filter(machine -> machine != null && machine.block().equals(kind))
                .reduce((first, second) -> second);
        return last.map(machine -> new Machine(kind, machine.sides(), machine.fuel())).orElseGet(() -> Machine.of(kind));
    }

    /**
     * Whether the golem's container links, or the storage's links when the board is selected, hold a link at the position. Used so the stylus can
     * say that marking the machine replaced a container link.
     */
    public static boolean hasContainerLink(ServerLevel level, Workshop workshop, @Nullable GolemEntity golem, BlockPos part) {
        if (golem != null && golem.getWorkplace(level).map(workplace -> workplace.links().stream().anyMatch(link -> link.pos().equals(part))).orElse(false)) {
            return true;
        }

        return liveStorage(level, workshop)
                .flatMap(storage -> SharedStorages.of(level).links(storage))
                .map(links -> links.stream().anyMatch(link -> link.pos().equals(part)))
                .orElse(false);
    }

    /**
     * Removes the container link at the position from the golem's workplace, or from the workshop's storage when the board is selected. Nothing
     * changes if there is no such link.
     */
    private static void removeContainerLink(ServerLevel level, Workshop workshop, @Nullable GolemEntity golem, BlockPos part) {
        if (golem != null) {
            golem.updateWorkplace(current -> current.withLinks(current.links().stream().filter(link -> !link.pos().equals(part)).toList()));
            return;
        }

        liveStorage(level, workshop).ifPresent(storage -> SharedStorages.of(level).links(storage).ifPresent(links ->
                SharedStorages.of(level).setLinks(storage, links.stream().filter(link -> !link.pos().equals(part)).toList())));
    }

    private static PartResult unlink(ServerLevel level, Workshop workshop, BlockPos part) {
        List<WorkshopPart> parts = workshop.parts().stream().filter(linked -> !linked.pos().equals(part)).toList();
        Workshops.of(level).put(workshop.withParts(parts));
        return PartResult.UNLINKED;
    }

    /**
     * @return the workshop with a board that the golem's sharing group belongs to, if any. A group without a board is not a workshop here.
     */
    public static Optional<Workshop> boardWorkshopOf(ServerLevel level, GolemEntity golem) {
        return golem.sharedStorage()
                .flatMap(storage -> Workshops.of(level).byStorage(storage))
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
