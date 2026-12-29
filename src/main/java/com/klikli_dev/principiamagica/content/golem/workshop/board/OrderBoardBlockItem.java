// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

import com.klikli_dev.principiamagica.content.golem.workshop.WorkshopBoards;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

/**
 * The item form of an order board. Shows a tooltip line when it carries saved links and parts from a broken board.
 * Refuses placement by the original owner when nothing can be restored (wrong dimension, original board still exists, or no valid link/part in
 * range), so the item and its restore token are kept for another try.
 */
public class OrderBoardBlockItem extends BlockItem {

    public OrderBoardBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult place(BlockPlaceContext context) {
        if (context.getLevel() instanceof ServerLevel level && context.getPlayer() instanceof ServerPlayer player) {
            SavedBoardLinks saved = context.getItemInHand().get(DataComponentRegistry.ORDER_BOARD_LINKS.get());
            if (saved != null && !saved.isEmpty() && saved.owner().isPresent() && saved.owner().get().equals(player.getUUID())) {
                if (Workshops.of(level).get(saved.token()).isPresent()) {
                    player.sendOverlayMessage(Component.translatable("message.principiamagica.workshop.board_restore_still_exists"));
                    return InteractionResult.FAIL;
                }
                if (!saved.dimension().equals(level.dimension())) {
                    player.sendOverlayMessage(Component.translatable("message.principiamagica.workshop.board_restore_other_dimension", saved.totalCount()));
                    return InteractionResult.FAIL;
                }
                if (WorkshopBoards.countRestorable(level, context.getClickedPos(), saved) == 0 && saved.totalCount() > 0) {
                    player.sendOverlayMessage(Component.translatable("message.principiamagica.workshop.board_restore_none_in_range", saved.totalCount()));
                    return InteractionResult.FAIL;
                }
            }
        }
        return super.place(context);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        SavedBoardLinks saved = stack.get(DataComponentRegistry.ORDER_BOARD_LINKS.get());
        if (saved != null && !saved.isEmpty()) {
            adder.accept(Component.translatable("tooltip.principiamagica.order_board.saved_links",
                    saved.links().size(), saved.parts().size()).withStyle(ChatFormatting.GRAY));
        }
        super.appendHoverText(stack, context, display, adder, flag);
    }
}
