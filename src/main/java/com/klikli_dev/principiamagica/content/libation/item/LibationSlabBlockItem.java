// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.item;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.libation.slab.QueuedOffering;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.List;
import java.util.function.Consumer;

/**
 * The item of a libation slab. A slab that is broken keeps its water, its libation and its queue as data components, which the tooltip
 * shows, see {@link DataComponentRegistry#STORED_WATER}, {@link DataComponentRegistry#STORED_LIBATION} and
 * {@link DataComponentRegistry#STORED_QUEUE}.
 */
public class LibationSlabBlockItem extends BlockItem {

    public LibationSlabBlockItem(Block block, Item.Properties properties) {
        super(block, properties.useBlockDescriptionPrefix());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        Libation stored = stack.get(DataComponentRegistry.STORED_LIBATION.get());
        if (stored != null && !stored.isEmpty()) {
            adder.accept(Component.translatable("tooltip.principiamagica.libation", stored.chain().text(), stored.volume(), stored.ka())
                    .withStyle(ChatFormatting.GRAY));
        }
        int water = stack.getOrDefault(DataComponentRegistry.STORED_WATER.get(), 0);
        if (water > 0) {
            adder.accept(Component.translatable("tooltip.principiamagica.slab.water", water).withStyle(ChatFormatting.GRAY));
        }
        List<QueuedOffering> queued = stack.getOrDefault(DataComponentRegistry.STORED_QUEUE.get(), List.of());
        int items = queued.stream().mapToInt(entry -> entry.stack().getCount()).sum();
        if (items > 0) {
            adder.accept(Component.translatable("tooltip.principiamagica.slab.queue", items).withStyle(ChatFormatting.GRAY));
        }
    }
}