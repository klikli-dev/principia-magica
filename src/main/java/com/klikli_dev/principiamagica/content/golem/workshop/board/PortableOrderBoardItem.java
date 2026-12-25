// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * The portable order board: a handheld order board, bound to one board of one workshop. Right-clicking an order board with it binds it, as anyone may
 * open that board. Using it in the air opens the board's screen while the item is in the player's inventory, from anywhere in the board's dimension.
 * <p>
 * The binding is checked on every use, see {@link BoardAccess}. A board that is gone, or a workshop that has no board any more, clears the binding; a
 * board in another dimension or a board whose chunk is not loaded keeps it, so the item works again when the player returns.
 */
public class PortableOrderBoardItem extends Item {

    public PortableOrderBoardItem(Properties properties) {
        super(properties);
    }

    /**
     * The one rule for a portable board used on a block, the same on the client and the server: the block takes the use exactly when it is an order
     * board. Any other block passes, so the game then sends the plain use of the item, which opens the bound board. A client that answered success
     * for every block would never send that use, see {@link RecipeTabletItem#takesBlockUse}.
     * <p>
     * The board's own use is kept off the item's use: {@link OrderBoardBlock#useItemOn} passes a portable board to this item, so the board's screen
     * does not open first.
     *
     * @return whether a portable board used on the block takes the use and binds to it
     */
    public static boolean takesBlockUse(Level level, BlockPos pos) {
        return level.hasChunkAt(pos) && level.getBlockEntity(pos) instanceof OrderBoardBlockEntity;
    }

    /**
     * Binds the item to the order board clicked, if the board has a workshop. The click is not passed on, so the board's own screen does not open.
     * A block that is not an order board passes, see {@link #takesBlockUse}.
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        BlockPos clicked = context.getClickedPos();
        if (!takesBlockUse(context.getLevel(), clicked)) {
            return InteractionResult.PASS;
        }

        if (!(context.getLevel() instanceof ServerLevel level)) {
            return InteractionResult.SUCCESS;
        }

        if (!(context.getPlayer() instanceof ServerPlayer player)) {
            return InteractionResult.FAIL;
        }

        ItemStack stack = context.getItemInHand();
        Optional<Workshop> workshop = WorkshopBoards.at(level, clicked);
        if (workshop.isEmpty()) {
            level.playSound(null, clicked, SoundRegistry.STYLUS_FAIL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            player.sendOverlayMessage(Component.translatable("message.principiamagica.portable_order_board.no_workshop"));
            return InteractionResult.FAIL;
        }

        BlockPos board = clicked.immutable();
        stack.set(DataComponentRegistry.ORDER_BOARD_BINDING.get(), new BoardBinding(workshop.get().id(), GlobalPos.of(level.dimension(), board)));
        level.playSound(null, clicked, SoundRegistry.STYLUS_SELECT.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        player.sendOverlayMessage(Component.translatable("message.principiamagica.portable_order_board.bound", board.getX(), board.getY(), board.getZ()));
        return InteractionResult.SUCCESS;
    }

    /**
     * Opens the bound board's screen. Unbound, or refused by the server's check, the player is told why; the binding is cleared only when the board
     * or its workshop is gone.
     */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }

        ItemStack stack = player.getItemInHand(hand);
        Optional<BoardBinding> binding = Optional.ofNullable(stack.get(DataComponentRegistry.ORDER_BOARD_BINDING.get()));
        if (binding.isEmpty()) {
            serverPlayer.sendOverlayMessage(Component.translatable("message.principiamagica.portable_order_board.unbound"));
            return InteractionResult.FAIL;
        }

        Optional<WorkshopBoardActions.Outcome> refused = BoardAccess.carried(binding.get()).refusal(serverPlayer);
        if (refused.isEmpty()) {
            level.playSound(null, player.blockPosition(), SoundRegistry.STYLUS_SELECT.get(), SoundSource.PLAYERS, 1.0F, 1.0F);
            OrderBoardMenu.openCarried(serverPlayer, binding.get());
            return InteractionResult.SUCCESS;
        }

        return refuse(serverPlayer, stack, refused.get());
    }

    /**
     * Tells the player why the bound board does not open, and clears the binding only when the board or its workshop is gone for good.
     */
    private static InteractionResult refuse(ServerPlayer player, ItemStack stack, WorkshopBoardActions.Outcome outcome) {
        switch (outcome) {
            case OTHER_DIMENSION -> player.sendOverlayMessage(Component.translatable("message.principiamagica.portable_order_board.other_dimension"));
            case NO_BOARD -> {
                stack.remove(DataComponentRegistry.ORDER_BOARD_BINDING.get());
                player.sendOverlayMessage(Component.translatable("message.principiamagica.portable_order_board.board_gone"));
            }
            case NO_WORKSHOP -> {
                stack.remove(DataComponentRegistry.ORDER_BOARD_BINDING.get());
                player.sendOverlayMessage(Component.translatable("message.principiamagica.portable_order_board.workshop_gone"));
            }
            default -> player.sendOverlayMessage(Component.translatable("message.principiamagica.portable_order_board.unbound"));
        }
        return InteractionResult.FAIL;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        Optional<BoardBinding> binding = Optional.ofNullable(stack.get(DataComponentRegistry.ORDER_BOARD_BINDING.get()));
        if (binding.isEmpty()) {
            adder.accept(Component.translatable("tooltip.principiamagica.portable_order_board.unbound").withStyle(ChatFormatting.GRAY));
            return;
        }

        BlockPos board = binding.get().board().pos();
        adder.accept(Component.translatable("tooltip.principiamagica.portable_order_board.bound", board.getX(), board.getY(), board.getZ(),
                binding.get().board().dimension().identifier().toString()).withStyle(ChatFormatting.GRAY));
    }
}
