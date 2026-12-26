// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.principiamagica.content.KeyCombo;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.core.component.DataComponentType;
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
 * The item of a clay seal. A seal with a configuration carries it in its kind's data component, see {@link #componentOf}, and the tooltip shows it, see
 * {@link SealText}. A default seal has no such component, so it stacks.
 * <p>
 * Crouching and right-clicking the air, or a block no seal can be placed on, with the seal in hand opens its settings, which apply to the whole
 * stack. Placing the seal carries the configuration onto the placed seal.
 */
public class SealItem extends BlockItem {

    private final SealKind kind;

    public SealItem(Block block, SealKind kind, Item.Properties properties) {
        super(block, properties.useBlockDescriptionPrefix());
        this.kind = kind;
    }

    /**
     * @return the kind of seal this item is
     */
    public SealKind kind() {
        return this.kind;
    }

    /**
     * The data component the seal's config is kept in on the item. Each kind has its own, so the component's type is the kind's config.
     */
    public static DataComponentType<SealConfig> componentOf(SealKind kind) {
        return switch (kind) {
            case ITEMS -> DataComponentRegistry.ITEMS_SEAL_CONFIG.get();
            case ATTRIBUTES -> DataComponentRegistry.ATTRIBUTES_SEAL_CONFIG.get();
        };
    }

    /**
     * @return the config the stack keeps, or the default config of the kind
     */
    public SealConfig configOf(ItemStack stack) {
        return stack.getOrDefault(componentOf(this.kind), SealConfig.defaultOf(this.kind));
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
            openHeld(serverPlayer, hand);
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * A crouched click on a block a seal cannot be placed on opens the settings of the seal in hand, the same as a crouched use in the air. Vanilla
     * only uses an item after its click on a block has passed, and a block use that fails stops the click there, so this is the point where the
     * click on the block is decided. A block with a container a seal can go on is placed on as before, or does nothing, see
     * {@link SealClicks#opensHeldSettingsOn}.
     * <p>
     * The client predicts the click and places nothing; the server opens the settings once. Another mod's cancellation of the item use, the
     * right-click event for the item, is honoured: a cancelled click is consumed without effect.
     */
    @Override
    public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        Level level = context.getLevel();
        if (player == null || !player.isShiftKeyDown() || !SealClicks.opensHeldSettingsOn(level, context.getClickedPos())) {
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

    /**
     * Opens the settings of the seal in the hand's slot: the selected slot for the main hand, the offhand slot for the offhand.
     */
    private static void openHeld(ServerPlayer player, InteractionHand hand) {
        Inventory inventory = player.getInventory();
        int slot = hand == InteractionHand.OFF_HAND ? Inventory.SLOT_OFFHAND : inventory.getSelectedSlot();
        SealMenu.openHeld(player, slot);
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        SealText.lines(this.configOf(stack)).forEach(adder);
        adder.accept(Component.translatable(this.kind.tooltipKey("hint_held"), KeyCombo.CROUCH_RIGHT_CLICK.component())
                .withStyle(ChatFormatting.DARK_GRAY));
        adder.accept(Component.translatable(this.kind.tooltipKey("hint_placed"), KeyCombo.CROUCH_RIGHT_CLICK.component())
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
