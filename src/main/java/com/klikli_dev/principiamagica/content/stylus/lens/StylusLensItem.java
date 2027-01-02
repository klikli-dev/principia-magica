// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.lens;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * A dual-mode Cut Lens that can be stored in a Lens Pouch or inventory and equipped onto a Casting Stylus.
 */
public class StylusLensItem extends Item {

    private final StylusLensKind kind;

    public StylusLensItem(Properties properties, StylusLensKind kind) {
        super(properties);
        this.kind = kind;
    }

    public StylusLensKind kind() {
        return this.kind;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> adder, TooltipFlag flag) {
        adder.accept(Component.translatable("tooltip.principiamagica.lens.solar_mode", this.kind.solarName())
                .withStyle(ChatFormatting.GOLD));
        adder.accept(Component.translatable("tooltip.principiamagica.lens.lunar_mode", this.kind.lunarName())
                .withStyle(ChatFormatting.AQUA));
    }
}
