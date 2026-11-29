// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.item;

import com.klikli_dev.principiamagica.content.KeyCombo;
import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.FluidRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.klikli_dev.principiamagica.registry.SoundRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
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
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.resource.ResourceStack;

import java.util.function.Consumer;

/**
 * Small terracotta unguentarium that holds up to {@value #CAPACITY} mB of a single {@link Libation}.
 * Empty phials and phials holding the exact same libation and amount stack up to {@value #STACK_SIZE}.
 */
public class ClayPhialItem extends Item {

    public static final int CAPACITY = 250;
    public static final int STACK_SIZE = 16;

    public ClayPhialItem(Properties properties) {
        super(properties);
    }

    public static void onRegisterCapabilities(RegisterCapabilitiesEvent event) {
        event.registerItem(Capabilities.Fluid.ITEM,
                (stack, access) -> new ClayPhialResourceHandler(access),
                ItemRegistry.CLAY_PHIAL.get());
    }

    /**
     * @return the libation in the phial, or empty if the phial is empty.
     */
    public static Libation getStored(ItemStack stack) {
        Libation libation = stack.get(DataComponentRegistry.STORED_LIBATION.get());
        return libation == null ? Libation.EMPTY : libation;
    }

    public static boolean isEmpty(ItemStack stack) {
        return getStored(stack).isEmpty();
    }

    public static boolean isFull(ItemStack stack) {
        return getStored(stack).volume() >= CAPACITY;
    }

    public static ItemStack createFilled(Chain chain, int amount) {
        ItemStack stack = new ItemStack(ItemRegistry.CLAY_PHIAL.get());
        int clamped = Math.min(amount, CAPACITY);
        if (clamped > 0) {
            stack.set(DataComponentRegistry.STORED_LIBATION.get(), new Libation(chain, clamped));
        }
        return stack;
    }

    @Override
    public Component getName(ItemStack stack) {
        Libation stored = getStored(stack);
        if (!stored.isEmpty()) {
            return Component.translatable("item.principiamagica.clay_phial.filled", stored.chain().text());
        }
        return super.getName(stack);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        ResourceHandler<FluidResource> blockHandler = level.getCapability(Capabilities.Fluid.BLOCK, pos, context.getClickedFace());
        if (blockHandler == null) {
            return InteractionResult.PASS;
        }
        Player player = context.getPlayer();
        if (player == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }

        InteractionHand hand = context.getHand();
        ItemAccess itemAccess = ItemAccess.forPlayerInteraction(player, hand).oneByOne();
        ResourceHandler<FluidResource> phialHandler = itemAccess.getCapability(Capabilities.Fluid.ITEM);
        if (phialHandler == null) {
            return InteractionResult.PASS;
        }

        FluidResource phialResource = phialHandler.getResource(0);
        int phialAmount = phialHandler.getAmountAsInt(0);

        if (phialResource.isEmpty() || phialAmount <= 0) {
            ResourceStack<FluidResource> moved = ResourceHandlerUtil.moveFirst(blockHandler, phialHandler, FluidRegistry::isLibation, CAPACITY, null);
            if (moved == null) {
                return InteractionResult.PASS;
            }
            level.playSound(null, pos, SoundRegistry.PHIAL_FILL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
            return InteractionResult.SUCCESS;
        }

        // Normal click pours into the block; crouch-click (or blocks that refuse insertion like Libation Slab) tops up.
        if (!player.isShiftKeyDown() || phialAmount >= CAPACITY) {
            ResourceStack<FluidResource> poured = ResourceHandlerUtil.moveFirst(
                    phialHandler, blockHandler, FluidRegistry::isLibation, CAPACITY, null);
            if (poured != null) {
                level.playSound(null, pos, SoundRegistry.PHIAL_EMPTY.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                return InteractionResult.SUCCESS;
            }
        }

        if (phialAmount < CAPACITY) {
            ResourceStack<FluidResource> toppedUp = ResourceHandlerUtil.moveFirst(
                    blockHandler, phialHandler, phialResource::equals, CAPACITY - phialAmount, null);
            if (toppedUp != null) {
                level.playSound(null, pos, SoundRegistry.PHIAL_FILL.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
                return InteractionResult.SUCCESS;
            }
        }

        return InteractionResult.PASS;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        adder.accept(Component.translatable("tooltip.principiamagica.clay_phial.hint_use", KeyCombo.RIGHT_CLICK.component()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
