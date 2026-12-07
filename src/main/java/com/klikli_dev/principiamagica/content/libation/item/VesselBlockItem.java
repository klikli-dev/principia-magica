// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.item;

import com.klikli_dev.principiamagica.content.chain.Libation;
import com.klikli_dev.principiamagica.content.libation.Offerings;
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
 * The item of a vessel. A vessel that is broken keeps its libation as the {@link DataComponentRegistry#STORED_LIBATION} component,
 * which the tooltip shows.
 */
public class VesselBlockItem extends BlockItem {

    public VesselBlockItem(Block block, Item.Properties properties) {
        super(block, properties.useBlockDescriptionPrefix());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        Libation stored = stack.get(DataComponentRegistry.STORED_LIBATION.get());
        if (stored != null && !stored.isEmpty()) {
            adder.accept(Component.translatable("tooltip.principiamagica.libation", stored.chain().text(), stored.volume(), stored.ka())
                    .withStyle(ChatFormatting.GRAY));
        }

        List<Item> sherds = stack.get(DataComponentRegistry.FIRED_SHERDS.get());
        if (sherds != null) {
            for (Item sherd : sherds) {
                Offerings.get(sherd).ifPresent(offering -> adder.accept(Component.translatable("tooltip.principiamagica.fired_sherd", Component.translatable(sherd.getDescriptionId()), offering.chain().text())
                        .withStyle(ChatFormatting.GRAY)));
            }
        }
    }
}
