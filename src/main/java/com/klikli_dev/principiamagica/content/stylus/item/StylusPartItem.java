// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

/**
 * An upgrade component (Shaft, Collet, or Handle) installed into a Casting Stylus via crafting.
 */
public class StylusPartItem extends Item {

    public enum Slot {
        SHAFT,
        COLLET,
        HANDLE
    }

    private final Slot slot;
    private final @Nullable StylusShaft shaft;
    private final @Nullable StylusCollet collet;
    private final @Nullable StylusHandle handle;

    private StylusPartItem(Properties properties, Slot slot, @Nullable StylusShaft shaft,
                           @Nullable StylusCollet collet, @Nullable StylusHandle handle) {
        super(properties);
        this.slot = slot;
        this.shaft = shaft;
        this.collet = collet;
        this.handle = handle;
    }

    public static StylusPartItem shaft(Properties properties, StylusShaft shaft) {
        return new StylusPartItem(properties, Slot.SHAFT, shaft, null, null);
    }

    public static StylusPartItem collet(Properties properties, StylusCollet collet) {
        return new StylusPartItem(properties, Slot.COLLET, null, collet, null);
    }

    public static StylusPartItem handle(Properties properties, StylusHandle handle) {
        return new StylusPartItem(properties, Slot.HANDLE, null, null, handle);
    }

    public Slot slot() {
        return this.slot;
    }

    public @Nullable StylusShaft shaft() {
        return this.shaft;
    }

    public @Nullable StylusCollet collet() {
        return this.collet;
    }

    public @Nullable StylusHandle handle() {
        return this.handle;
    }

    public boolean isAlreadyInstalled(ItemStack stylus) {
        return switch (this.slot) {
            case SHAFT -> CastingStylusData.shaft(stylus) == this.shaft;
            case COLLET -> CastingStylusData.collet(stylus) == this.collet;
            case HANDLE -> CastingStylusData.handle(stylus) == this.handle;
        };
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display,
                                Consumer<Component> adder, TooltipFlag flag) {
        adder.accept(Component.translatable("tooltip.principiamagica.stylus_part.slot_" + this.slot.name().toLowerCase())
                .withStyle(ChatFormatting.GRAY));
    }
}
