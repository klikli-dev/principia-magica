// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.item;

import com.klikli_dev.principiamagica.content.golem.item.StylusItem;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * T3 Electrum Stylus: preserves all Copper Stylus capabilities with double the golem selection and link reach (128 blocks).
 */
public class ElectrumStylusItem extends StylusItem {

    public static final double RANGE = 128.0;

    public ElectrumStylusItem(Properties properties) {
        super(properties);
    }

    @Override
    protected double selectionRange() {
        return RANGE;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        adder.accept(Component.translatable("tooltip.principiamagica.electrum_stylus.range", (int) RANGE).withStyle(ChatFormatting.GOLD));
        super.appendHoverText(stack, context, display, adder, flag);
    }
}
