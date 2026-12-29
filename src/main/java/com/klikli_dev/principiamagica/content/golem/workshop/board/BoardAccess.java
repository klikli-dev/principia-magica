// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

import java.util.Optional;

/**
 * The right a player has to use an order board's screen, as one object for both ways in: standing at the board, or holding a portable order board
 * bound to it. The menu and every action ask this object, so the reach and the binding are checked in one place, and again on every action.
 *
 * @param source  how the player reaches the board
 * @param board   the board's position
 * @param binding the binding of the carried item; empty for a player at the board
 */
public record BoardAccess(Source source, BlockPos board, Optional<BoardBinding> binding) {

    /**
     * How the player reaches the board.
     */
    public enum Source {
        /** The player stands within reach of the board. */
        AT_BOARD,
        /** The player carries a portable order board bound to the board, and may be anywhere in the board's dimension. */
        CARRIED
    }

    public static final StreamCodec<RegistryFriendlyByteBuf, BoardAccess> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.idMapper(id -> id == Source.CARRIED.ordinal() ? Source.CARRIED : Source.AT_BOARD, Source::ordinal), BoardAccess::source,
            BlockPos.STREAM_CODEC, BoardAccess::board,
            ByteBufCodecs.optional(BoardBinding.STREAM_CODEC), BoardAccess::binding,
            BoardAccess::new
    );

    /**
     * @return the access of a player standing at the board
     */
    public static BoardAccess atBoard(BlockPos board) {
        return new BoardAccess(Source.AT_BOARD, board, Optional.empty());
    }

    /**
     * @return the access of a player who carries a portable board bound to the binding's board
     */
    public static BoardAccess carried(BoardBinding binding) {
        return new BoardAccess(Source.CARRIED, binding.board().pos(), Optional.of(binding));
    }

    /**
     * @return whether the player may use the board now
     */
    public boolean valid(ServerPlayer player) {
        return refusal(player).isEmpty();
    }

    /**
     * Why the player may not use the board now, checked on the server every time.
     *
     * @return the outcome that refuses the use, empty if the player may use the board
     */
    public Optional<WorkshopBoardActions.Outcome> refusal(ServerPlayer player) {
        return switch (this.source) {
            case AT_BOARD -> atBoardRefusal(player);
            case CARRIED -> carriedRefusal(player);
        };
    }

    private Optional<WorkshopBoardActions.Outcome> atBoardRefusal(ServerPlayer player) {
        boolean inReach = player.distanceToSqr(Vec3.atCenterOf(this.board)) <= WorkshopBoardActions.MAX_DISTANCE_SQR;
        boolean boardThere = inReach && player.level().hasChunkAt(this.board)
                && player.level().getBlockEntity(this.board) instanceof OrderBoardBlockEntity;
        return boardThere ? Optional.empty() : Optional.of(WorkshopBoardActions.Outcome.NO_BOARD);
    }

    private Optional<WorkshopBoardActions.Outcome> carriedRefusal(ServerPlayer player) {
        if (this.binding.isEmpty()) {
            return Optional.of(WorkshopBoardActions.Outcome.NOT_CARRIED);
        }

        BoardBinding bound = this.binding.get();
        if (!player.level().dimension().equals(bound.board().dimension())) {
            return Optional.of(WorkshopBoardActions.Outcome.OTHER_DIMENSION);
        }

        if (carriedStack(player, bound).isEmpty()) {
            return Optional.of(WorkshopBoardActions.Outcome.NOT_CARRIED);
        }

        if (!(player.level() instanceof ServerLevel level)) {
            return Optional.of(WorkshopBoardActions.Outcome.NO_BOARD);
        }

        if (!level.hasChunkAt(this.board)) {
            // Asleep: the board's chunk is not loaded, so the board is not called gone. The saved workshop says where its board is, and that is enough
            // to show it and to take orders; the actions that need the block itself are refused, see WorkshopBoardActions.
            boolean ours = Workshops.of(level).get(bound.workshop())
                    .filter(workshop -> workshop.board().equals(Optional.of(bound.board())))
                    .isPresent();
            return ours ? Optional.empty() : Optional.of(WorkshopBoardActions.Outcome.NO_WORKSHOP);
        }

        if (!(level.getBlockEntity(this.board) instanceof OrderBoardBlockEntity)) {
            return Optional.of(WorkshopBoardActions.Outcome.NO_BOARD);
        }

        Optional<Workshop> workshop = WorkshopBoards.at(level, this.board);
        if (workshop.isEmpty() || !workshop.get().id().equals(bound.workshop())) {
            return Optional.of(WorkshopBoardActions.Outcome.NO_WORKSHOP);
        }

        return Optional.empty();
    }

    /**
     * The workshop the access is for, read the same way for both sources: at the board, the board's workshop; carried, the bound workshop. Does not
     * load a chunk, so a carried access to an asleep board still finds its workshop.
     *
     * @return the workshop, if the access has one
     */
    public Optional<Workshop> workshop(ServerLevel level) {
        return switch (this.source) {
            case AT_BOARD -> WorkshopBoards.at(level, this.board);
            case CARRIED -> this.binding.flatMap(bound -> Workshops.of(level).get(bound.workshop()));
        };
    }

    /**
     * @return the stack of the player's inventory that is a portable order board bound to the binding, if the player carries one
     */
    public static Optional<ItemStack> carriedStack(ServerPlayer player, BoardBinding binding) {
        for (ItemStack stack : player.getInventory()) {
            if (stack.is(ItemRegistry.PORTABLE_ORDER_BOARD.get()) && binding.equals(stack.get(DataComponentRegistry.ORDER_BOARD_BINDING.get()))) {
                return Optional.of(stack);
            }
        }
        return Optional.empty();
    }
}
