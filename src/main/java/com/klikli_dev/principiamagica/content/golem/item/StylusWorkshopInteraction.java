// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.Plurals;
import com.klikli_dev.principiamagica.content.golem.ai.behaviour.ContainerAccess;
import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workplace.ContainerRole;
import com.klikli_dev.principiamagica.content.golem.workplace.shared.GroupKind;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.MachineSide;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopPart;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopBoardActions;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards.ConnectResult;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards.PartResult;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopParts;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSelection;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.mat.WorkMatBlock;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * A stylus click on an order board or a workshop part. A board connects the selected golem's group to the board's workshop, or disconnects it again.
 * A part is linked to or unlinked from a workshop: the workshop of the selected golem, or the workshop the stylus has selected when no golem is selected.
 * Both ways share one rule, see {@link #togglePart}. Every outcome says what happened, with its own sound, so the player is never left guessing.
 * <p>
 * A machine block is a part only where its workshop may take it: a linked machine always is; an unlinked one is a part for a golem of a workshop with
 * a board, and otherwise an ordinary block for the stylus, a container like any other.
 */
final class StylusWorkshopInteraction {

    private StylusWorkshopInteraction() {
    }

    /**
     * A board or a part clicked with a golem selected. A sneak-click on a face of a machine linked to the golem's workshop cycles the face's role, the
     * same as with the workshop selected, see {@link #partWithoutGolem}. Every other click links or unlinks the part.
     *
     * @param face     the face of the clicked block
     * @param sneaking whether the player is sneaking
     * @return whether the click is a board or a part click, and so handled here and not as a work area corner or container link
     */
    static boolean interact(ServerLevel level, ServerPlayer player, GolemEntity golem, BlockPos clicked, Direction face, boolean sneaking) {
        // Any block of a formed archive wall resolves to its index, see WorkshopParts.linkPosition
        BlockPos pos = WorkshopParts.linkPosition(level, clicked);
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof OrderBoardBlock) {
            connect(level, player, golem, pos);
            StylusItem.syncWorkplace(player, golem);
            return true;
        }

        // With a golem selected only the allowed machine blocks are marked: any other block stays a container link, so modded chests keep working
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isEmpty() && golem.groupKind().equals(Optional.of(GroupKind.CRAFTING))
                && !ContainerAccess.isWorkshopPart(level, pos)
                && (state.getBlock() instanceof WorkMatBlock || WorkshopParts.isAllowed(state))) {
            toggleWorkstation(level, player, golem, pos, state);
            StylusItem.syncWorkplace(player, golem);
            return true;
        }
        boolean machineOfWorkshop = WorkshopParts.isAllowed(state) && workshop.isPresent();
        if (WorkshopParts.isBuiltPart(state) || ContainerAccess.isWorkshopPart(level, pos) || machineOfWorkshop) {
            if (sneaking && workshop.isPresent() && workshop.get().partAt(pos).flatMap(WorkshopPart::machine).isPresent()) {
                cycleSide(level, player, workshop.get(), pos, face);
            } else {
                togglePart(level, player, golem, pos);
            }
            StylusItem.syncWorkplace(player, golem);
            return true;
        }

        return false;
    }

    /**
     * Links, replaces, or unlinks a lone crafting golem's single workstation (a {@link WorkMatBlock} or an allowed machine block).
     * Blocks in {@link WorkshopParts#MACHINE_DENIED} (chests, barrels, hoppers) never enter here and remain normal container links.
     */
    private static void toggleWorkstation(ServerLevel level, ServerPlayer player, GolemEntity golem, BlockPos pos, BlockState state) {
        if (!player.getUUID().equals(golem.getOwnerUUID())) {
            fail(level, pos, player, "message.principiamagica.workshop.not_owner");
            return;
        }
        if (!golem.linksActive()) {
            fail(level, pos, player, "message.principiamagica.stylus.links_other_dimension");
            return;
        }
        BlockPos current = golem.getWorkstation();
        if (pos.equals(current)) {
            golem.setWorkstation(null);
            feedback(level, pos, player, SoundRegistry.STYLUS_UNLINK.get(), "message.principiamagica.stylus.workstation_unlinked");
            return;
        }
        BlockPos origin = StylusItem.anchorOf(golem);
        if (!WorkshopParts.inRange(origin, pos)) {
            fail(level, pos, player, "message.principiamagica.stylus.workstation_out_of_range", WorkshopParts.range());
            return;
        }
        if (!(state.getBlock() instanceof WorkMatBlock) && !ContainerAccess.hasItemCapability(level, pos)) {
            fail(level, pos, player, "message.principiamagica.workshop.not_a_part");
            return;
        }
        boolean replaced = current != null;
        golem.setWorkstation(pos);
        if (replaced) {
            feedback(level, pos, player, SoundRegistry.STYLUS_LINK_SUPPLY.get(), "message.principiamagica.stylus.workstation_replaced");
        } else {
            feedback(level, pos, player, SoundRegistry.STYLUS_LINK_SUPPLY.get(), "message.principiamagica.stylus.workstation_linked");
        }
    }

    /**
     * A part clicked with no golem selected. The part links to or unlinks from the workshop the stylus has selected. With no workshop selected, an
     * unlinked part is not part of a workshop, and a linked part is in one, so nothing is wrong with it. An unlinked machine block with no workshop
     * selected is no part at all: the click is not handled here.
     * <p>
     * A sneak-click on a face of a machine that is marked in the selected workshop cycles the face's role instead, see {@link #cycleSide}: the machine
     * stays linked. Every other click on a part links or unlinks it, sneaking or not, as before.
     *
     * @param face     the face of the part's block that was clicked
     * @param sneaking whether the player is sneaking
     * @return whether the click was a part click, and so was handled here
     */
    static boolean partWithoutGolem(ServerLevel level, ServerPlayer player, ItemStack stylus, BlockPos clicked, Direction face, boolean sneaking) {
        BlockPos part = WorkshopParts.linkPosition(level, clicked);
        BlockState state = level.getBlockState(part);
        boolean linked = Workshops.of(level).isLinkedPart(level.dimension(), part);
        boolean built = WorkshopParts.isBuiltPart(state);
        // An unlinked block is a part only if the selected workshop may mark it: a machine, with an item capability. Any other block is an ordinary one.
        if (!linked && !built && !WorkshopParts.canMark(level, part, true)) {
            return false;
        }

        Optional<UUID> selected = Optional.ofNullable(stylus.get(DataComponentRegistry.STYLUS_WORKSHOP.get()));
        if (selected.isEmpty()) {
            if (!linked && !built) {
                return false;
            }

            if (!linked) {
                fail(level, part, player, "message.principiamagica.workshop.not_in_workshop");
            }
            return true;
        }

        Optional<Workshop> workshop = Workshops.of(level).get(selected.get());
        if (workshop.isEmpty()) {
            // The selected workshop is gone: the stylus forgets it, so the next click is not taken by it
            stylus.remove(DataComponentRegistry.STYLUS_WORKSHOP.get());
            fail(level, part, player, "message.principiamagica.stylus.workshop_gone");
            return true;
        }

        if (sneaking && workshop.get().partAt(part).flatMap(WorkshopPart::machine).isPresent()) {
            cycleSide(level, player, workshop.get(), part, face);
            return true;
        }

        togglePart(level, player, null, workshop.get(), part);
        return true;
    }

    /**
     * Sets the role of a machine's face to the next one: any, input, output, and any again. The owner only: anyone else is told, and nothing
     * changes. The message names the role the face has now, and the role the next sneak-click makes.
     */
    private static void cycleSide(ServerLevel level, ServerPlayer player, Workshop workshop, BlockPos machine, Direction face) {
        MachineSide present = workshop.partAt(machine).flatMap(WorkshopPart::machine).map(found -> found.sideOf(face)).orElse(MachineSide.ANY);
        MachineSide now = present.next();
        WorkshopBoardActions.Outcome outcome = WorkshopBoardActions.setSide(player, level, workshop, machine, face, now);
        switch (outcome) {
            case DONE -> feedback(level, machine, player, SoundRegistry.STYLUS_LINK_SUPPLY.get(), "message.principiamagica.workshop.side_set",
                    MachineSide.faceName(face), now.displayName(), now.next().displayName());
            case NOT_OWNER -> fail(level, machine, player, "message.principiamagica.workshop.not_owner");
            default -> fail(level, machine, player, "message.principiamagica.workshop.side_unchanged");
        }
    }

    /**
     * A container clicked with a workshop selected (and no golem selected). Cycles (plain) or removes (sneaking) the container's link on the
     * selected workshop.
     *
     * @return whether the click acted on a container or linked container of the workshop
     */
    static boolean containerWithoutGolem(ServerLevel level, ServerPlayer player, ItemStack stylus, BlockPos pos, Direction face, boolean sneaking) {
        UUID selected = stylus.get(DataComponentRegistry.STYLUS_WORKSHOP.get());
        if (selected == null) {
            return false;
        }
        Optional<Workshop> workshop = Workshops.of(level).get(selected);
        if (workshop.isEmpty()) {
            stylus.remove(DataComponentRegistry.STYLUS_WORKSHOP.get());
            fail(level, pos, player, "message.principiamagica.stylus.workshop_gone");
            return true;
        }
        boolean linked = workshop.get().linkAt(pos).isPresent();
        if (!linked && !ContainerAccess.hasItemCapability(level, pos)) {
            return false;
        }
        WorkshopBoards.ContainerToggleOutcome outcome = WorkshopBoards.toggleContainer(player, level, workshop.get(), pos, face, sneaking);
        switch (outcome.result()) {
            case SET -> {
                ContainerRole role = outcome.role();
                if (role != null) {
                    Component roleName = Component.translatable("golem_role.principiamagica." + role.getSerializedName());
                    feedback(level, pos, player, linkSound(role), "message.principiamagica.stylus.link_set", roleName);
                }
            }
            case REMOVED -> feedback(level, pos, player, SoundRegistry.STYLUS_UNLINK.get(), "message.principiamagica.stylus.link_removed");
            case NOT_OWNER -> fail(level, pos, player, "message.principiamagica.workshop.not_owner");
            case OTHER_DIMENSION -> fail(level, pos, player, "message.principiamagica.workshop.other_dimension");
            case OUT_OF_RANGE -> fail(level, pos, player, "message.principiamagica.workshop.out_of_range", WorkshopParts.range());
            case NOT_A_CONTAINER -> fail(level, pos, player, "message.principiamagica.stylus.nothing_to_remove");
            case FULL -> fail(level, pos, player, "message.principiamagica.workshop.full", Workshop.MAX_LINKS);
        }
        return true;
    }

    private static SoundEvent linkSound(ContainerRole role) {
        return switch (role) {
            case SUPPLY -> SoundRegistry.STYLUS_LINK_SUPPLY.get();
            case DEPOSIT -> SoundRegistry.STYLUS_LINK_DEPOSIT.get();
            case BOTH -> SoundRegistry.STYLUS_LINK_BOTH.get();
            case SORTED -> SoundRegistry.STYLUS_LINK_SORTED.get();
            case CATCH_ALL, INTAKE -> SoundRegistry.STYLUS_LINK_CATCH_ALL.get();
        };
    }

    private static void connect(ServerLevel level, ServerPlayer player, GolemEntity golem, BlockPos board) {
        ConnectResult result = WorkshopBoards.connect(player, level, board, golem);
        switch (result) {
            case CONNECTED -> feedback(level, board, player, SoundRegistry.STYLUS_LINK_BOTH.get(), "message.principiamagica.workshop.connected");
            case CONNECTED_DISCARDED -> feedback(level, board, player, SoundRegistry.STYLUS_LINK_BOTH.get(), "message.principiamagica.workshop.connected_discarded");
            case DISCONNECTED -> feedback(level, board, player, SoundRegistry.STYLUS_UNLINK.get(), "message.principiamagica.workshop.disconnected");
            case NOT_OWNER -> fail(level, board, player, "message.principiamagica.workshop.not_owner");
            case OTHER_DIMENSION -> fail(level, board, player, "message.principiamagica.workshop.other_dimension");
            case LINKS_OTHER_DIMENSION -> fail(level, board, player, "message.principiamagica.stylus.links_other_dimension");
            case NOT_CRAFTER -> fail(level, board, player, "message.principiamagica.workshop.not_crafter");
            case TWO_BOARDS -> fail(level, board, player, "message.principiamagica.workshop.two_boards");
            case FULL -> fail(level, board, player, "message.principiamagica.workshop.members_full", Workshop.MAX_MEMBERS);
        }
    }

    /**
     * The golem's part click: the part toggles for the golem's workshop. A golem with no workshop is not part of one.
     */
    private static void togglePart(ServerLevel level, ServerPlayer player, GolemEntity golem, BlockPos part) {
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isEmpty()) {
            fail(level, part, player, "message.principiamagica.workshop.not_in_workshop");
            return;
        }

        togglePart(level, player, golem, workshop.get(), part);
    }

    /**
     * The one rule of a part click, for a golem's workshop and for the selected workshop alike: the workshop needs its board in this dimension, and
     * then the part is linked or unlinked as {@link WorkshopBoards#togglePart} decides.
     *
     * @param golem the golem selected on the stylus, or null for the selected workshop
     */
    private static void togglePart(ServerLevel level, ServerPlayer player, @Nullable GolemEntity golem, Workshop workshop, BlockPos part) {
        if (workshop.board().isEmpty()) {
            fail(level, part, player, "message.principiamagica.workshop.not_in_workshop");
            return;
        }

        GlobalPos board = workshop.board().get();
        if (!board.dimension().equals(level.dimension())) {
            fail(level, part, player, "message.principiamagica.workshop.other_dimension");
            return;
        }

        // A machine that was a container of the golems' storage loses that link when it is marked, and the player is told so
        boolean replacesLink = workshop.partAt(part).isEmpty() && WorkshopBoards.hasContainerLink(level, workshop, golem, part);
        PartResult result = WorkshopBoards.togglePart(player, level, board.pos(), part, golem);
        WorkshopSelection.sync(level, workshop.id());
        switch (result) {
            case LINKED -> {
                if (replacesLink) {
                    feedback(level, part, player, SoundRegistry.STYLUS_LINK_SUPPLY.get(), "message.principiamagica.workshop.part_linked_replaced_link");
                } else {
                    feedback(level, part, player, SoundRegistry.STYLUS_LINK_SUPPLY.get(), "message.principiamagica.workshop.part_linked");
                }
            }
            case UNLINKED -> feedback(level, part, player, SoundRegistry.STYLUS_UNLINK.get(), "message.principiamagica.workshop.part_unlinked");
            case NOT_IN_WORKSHOP -> fail(level, part, player, "message.principiamagica.workshop.not_in_workshop");
            case NOT_OWNER -> fail(level, part, player, "message.principiamagica.workshop.not_owner");
            case OTHER_DIMENSION -> fail(level, part, player, "message.principiamagica.workshop.other_dimension");
            case OUT_OF_RANGE -> fail(level, part, player, "message.principiamagica.workshop.out_of_range", WorkshopParts.range());
            case NOT_A_PART -> fail(level, part, player, "message.principiamagica.workshop.not_a_part");
            case LINKED_ELSEWHERE -> fail(level, part, player, "message.principiamagica.workshop.part_linked_elsewhere");
            case FULL -> fail(level, part, player, "message.principiamagica.workshop.full", Workshop.MAX_PARTS);
            case ARCHIVE_NEEDS_RECTANGLE -> fail(level, part, player, "message.principiamagica.workshop.archive.needs_rectangle");
            case ARCHIVE_ONLY_ONE_INDEX -> fail(level, part, player, "message.principiamagica.workshop.archive.only_one_index");
            case ARCHIVE_TOO_LARGE -> fail(level, part, player, "message.principiamagica.workshop.archive.too_large");
        }
    }

    private static void feedback(ServerLevel level, BlockPos pos, ServerPlayer player, SoundEvent sound, String key, Object... args) {
        level.playSound(null, pos, sound, SoundSource.BLOCKS, 1.0F, 1.0F);
        player.sendOverlayMessage(Component.translatable(key, args));
    }

    private static void fail(ServerLevel level, BlockPos pos, ServerPlayer player, String key, Object... args) {
        feedback(level, pos, player, SoundRegistry.STYLUS_FAIL.get(), key, args);
    }
}
