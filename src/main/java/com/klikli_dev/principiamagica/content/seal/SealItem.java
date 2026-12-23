// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.principiamagica.content.KeyCombo;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

/**
 * The item of a clay seal. A seal with a configuration carries it as {@link DataComponentRegistry#SEAL_CONFIG}, and the tooltip shows it, see
 * {@link SealText}. A default seal has no such component, so it stacks.
 * <p>
 * Crouching and right-clicking the air with the seal in hand opens its settings, which apply to the whole stack. Placing the seal carries the
 * configuration onto the placed seal.
 */
public class SealItem extends BlockItem {

    public SealItem(Block block, Item.Properties properties) {
        super(block, properties.useBlockDescriptionPrefix());
    }

    /**
     * Crouching with the seal in hand opens its settings. A plain use is not handled here, so the item is used as before.
     */
    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        if (player instanceof ServerPlayer serverPlayer) {
            Inventory inventory = serverPlayer.getInventory();
            int slot = hand == InteractionHand.OFF_HAND ? Inventory.SLOT_OFFHAND : inventory.getSelectedSlot();
            SealMenu.openHeld(serverPlayer, slot);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        SealConfig config = stack.getOrDefault(DataComponentRegistry.SEAL_CONFIG.get(), SealConfig.DEFAULT);
        SealText.lines(config).forEach(adder);
        adder.accept(Component.translatable("tooltip.principiamagica.clay_seal.hint_held", KeyCombo.CROUCH_RIGHT_CLICK.component())
                .withStyle(ChatFormatting.DARK_GRAY));
        adder.accept(Component.translatable("tooltip.principiamagica.clay_seal.hint_placed", KeyCombo.CROUCH_RIGHT_CLICK.component())
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
