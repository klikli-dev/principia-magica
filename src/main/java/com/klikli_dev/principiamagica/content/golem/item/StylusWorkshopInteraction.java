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
import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardBlock;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

/**
 * A stylus click on an order board or a workshop part, for the golem selected on the stylus. A board connects the golem's group to the board's
 * workshop, or disconnects it again. A part is linked to or unlinked from the workshop of the golem. Every outcome says what happened, with its
 * own sound, so the player is never left guessing.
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

    private static void togglePart(ServerLevel level, ServerPlayer player, GolemEntity golem, BlockPos part) {
        Optional<Workshop> workshop = WorkshopBoards.boardWorkshopOf(level, golem);
        if (workshop.isEmpty() || workshop.get().board().isEmpty()) {
            fail(level, part, player, "message.principiamagica.workshop.not_in_workshop");
            return;
        }

        GlobalPos board = workshop.get().board().get();
        if (!board.dimension().equals(level.dimension())) {
            fail(level, part, player, "message.principiamagica.workshop.other_dimension");
            return;
        }

        PartResult result = WorkshopBoards.togglePart(player, level, board.pos(), part, golem);
        WorkshopSelection.sync(level, workshop.get().id());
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
