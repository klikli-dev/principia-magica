// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal;

import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.block.Block;

import java.util.function.Consumer;

/**
 * The item of a clay seal. A seal with a configuration carries it as {@link DataComponentRegistry#SEAL_CONFIG}, and the tooltip shows it, see
 * {@link SealText}. A default seal has no such component, so it stacks.
 */
public class SealItem extends BlockItem {

    public SealItem(Block block, Item.Properties properties) {
        super(block, properties.useBlockDescriptionPrefix());
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        SealConfig config = stack.getOrDefault(DataComponentRegistry.SEAL_CONFIG.get(), SealConfig.DEFAULT);
        SealText.lines(config).forEach(adder);
    }
}
