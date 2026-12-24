// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards.ConnectResult;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards.PartResult;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopParts;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopSelection;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlock;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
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
 */
final class StylusWorkshopInteraction {

    private StylusWorkshopInteraction() {
    }

    /**
     * @return whether the clicked block is a board or a part, and so the click is handled here and not as a work area corner or container link
     */
    static boolean interact(ServerLevel level, ServerPlayer player, GolemEntity golem, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof OrderBoardBlock) {
            connect(level, player, golem, pos);
            StylusItem.syncWorkplace(player, golem);
            return true;
        }

        if (WorkshopParts.isPart(state)) {
            togglePart(level, player, golem, pos);
            StylusItem.syncWorkplace(player, golem);
            return true;
        }

        return false;
    }

    /**
     * A part clicked with no golem selected. The part links to or unlinks from the workshop the stylus has selected. With no workshop selected, an
     * unlinked part is not part of a workshop, and a linked part is in one, so nothing is wrong with it.
     */
    static void partWithoutGolem(ServerLevel level, ServerPlayer player, ItemStack stylus, BlockPos part) {
        Optional<UUID> selected = Optional.ofNullable(stylus.get(DataComponentRegistry.STYLUS_WORKSHOP.get()));
        if (selected.isEmpty()) {
            if (Workshops.of(level).all().stream().noneMatch(workshop -> workshop.partAt(part).isPresent())) {
                fail(level, part, player, "message.principiamagica.workshop.not_in_workshop");
            }
            return;
        }

        Optional<Workshop> workshop = Workshops.of(level).get(selected.get());
        if (workshop.isEmpty()) {
            // The selected workshop is gone: the stylus forgets it, so the next click is not taken by it
            stylus.remove(DataComponentRegistry.STYLUS_WORKSHOP.get());
            fail(level, part, player, "message.principiamagica.stylus.workshop_gone");
            return;
        }

        togglePart(level, player, null, workshop.get(), part);
    }

    private static void connect(ServerLevel level, ServerPlayer player, GolemEntity golem, BlockPos board) {
        ConnectResult result = WorkshopBoards.connect(player, level, board, golem);
        switch (result) {
            case CONNECTED -> feedback(level, board, player, SoundRegistry.STYLUS_LINK_BOTH.get(), "message.principiamagica.workshop.connected");
            case DISCONNECTED -> feedback(level, board, player, SoundRegistry.STYLUS_UNLINK.get(), "message.principiamagica.workshop.disconnected");
            case NOT_OWNER -> fail(level, board, player, "message.principiamagica.workshop.not_owner");
            case OTHER_DIMENSION -> fail(level, board, player, "message.principiamagica.workshop.other_dimension");
            case LINKS_OTHER_DIMENSION -> fail(level, board, player, "message.principiamagica.stylus.links_other_dimension");
            case NOT_STORAGE -> fail(level, board, player, "message.principiamagica.workshop.not_storage");
            case TWO_BOARDS -> fail(level, board, player, "message.principiamagica.workshop.two_boards");
            case UNLOADED_GROUP -> fail(level, board, player, "message.principiamagica.workshop.unloaded_group");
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

        PartResult result = WorkshopBoards.togglePart(player, level, board.pos(), part, golem);
        WorkshopSelection.sync(level, workshop.id());
        switch (result) {
            case LINKED -> feedback(level, part, player, SoundRegistry.STYLUS_LINK_SUPPLY.get(), "message.principiamagica.workshop.part_linked");
            case UNLINKED -> feedback(level, part, player, SoundRegistry.STYLUS_UNLINK.get(), "message.principiamagica.workshop.part_unlinked");
            case NOT_IN_WORKSHOP -> fail(level, part, player, "message.principiamagica.workshop.not_in_workshop");
            case NOT_OWNER -> fail(level, part, player, "message.principiamagica.workshop.not_owner");
            case OTHER_DIMENSION -> fail(level, part, player, "message.principiamagica.workshop.other_dimension");
            case OUT_OF_RANGE -> fail(level, part, player, "message.principiamagica.workshop.out_of_range", WorkshopParts.range());
            case NOT_A_PART -> fail(level, part, player, "message.principiamagica.workshop.not_a_part");
            case FULL -> fail(level, part, player, "message.principiamagica.workshop.full", Workshop.MAX_PARTS);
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
