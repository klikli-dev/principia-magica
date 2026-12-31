// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.gauge;

import com.klikli_dev.principiamagica.content.KeyCombo;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

import java.util.function.Consumer;

/**
 * The item of the Principle Gauge. Sneak-using it in the air, or on a block that cannot host a gauge,
 * opens the principle picker so the gauge can be configured before placing.
 */
public class PrincipleGaugeItem extends BlockItem {

    public PrincipleGaugeItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            openHeld(serverPlayer, hand);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        if (player == null || !player.isShiftKeyDown()) {
            return super.useOn(context);
        }
        if (context.getClickedFace().getAxis().isHorizontal()
                && level.getBlockEntity(context.getClickedPos()) instanceof LibationContainer) {
            return super.useOn(context);
        }

        PlayerInteractEvent.RightClickItem event = new PlayerInteractEvent.RightClickItem(player, context.getHand());
        NeoForge.EVENT_BUS.post(event);
        if (event.isCanceled()) {
            return InteractionResult.CONSUME;
        }

        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            openHeld(serverPlayer, context.getHand());
        }
        return InteractionResult.SUCCESS;
    }

    private static void openHeld(ServerPlayer player, InteractionHand hand) {
        Inventory inventory = player.getInventory();
        int slot = hand == InteractionHand.OFF_HAND ? Inventory.SLOT_OFFHAND : inventory.getSelectedSlot();
        PrincipleGaugeMenu.openHeld(player, slot);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        Chain filter = stack.get(DataComponentRegistry.GAUGE_FILTER.get());
        if (filter != null && !filter.isEmpty()) {
            adder.accept(Component.translatable("tooltip.principiamagica.principle_gauge.filter", filter.text())
                    .withStyle(ChatFormatting.GRAY));
        }
        adder.accept(Component.translatable("tooltip.principiamagica.principle_gauge.hint_held", KeyCombo.CROUCH_RIGHT_CLICK.component())
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
