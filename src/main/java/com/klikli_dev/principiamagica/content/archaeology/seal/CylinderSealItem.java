// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.seal;

import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.Optional;
import java.util.function.Consumer;

/**
 * A cylinder seal: a limited-charge item attuned to a family or polarity. In the offering slot of the Scribe's Desk, each charge probes every
 * open gap of the papyrus at once, see {@code DeskActions#seal}. The seal crumbles after its last charge, and it cannot be recharged.
 * <p>
 * Used in the hand it does nothing. The attunement and the charges are kept in {@link DataComponentRegistry#CYLINDER_SEAL_DATA}.
 */
public class CylinderSealItem extends Item {

    /**
     * The colour of the charge bar, a brass tone.
     */
    private static final int BAR_COLOR = 0xC9A24A;

    public CylinderSealItem(Properties properties) {
        super(properties);
    }

    /**
     * @return a seal attuned to the attunement, with all its charges.
     */
    public static ItemStack create(Attunement attunement) {
        return create(attunement, CylinderSealData.MAX_CHARGES);
    }

    /**
     * @return a seal attuned to the attunement, with the charges, clamped to the seal's range.
     */
    public static ItemStack create(Attunement attunement, int charges) {
        ItemStack stack = new ItemStack(ItemRegistry.CYLINDER_SEAL.get());
        stack.set(DataComponentRegistry.CYLINDER_SEAL_DATA.get(), new CylinderSealData(attunement, charges));
        return stack;
    }

    /**
     * @return the attunement and charges of the seal, empty if the stack is not a cylinder seal.
     */
    public static Optional<CylinderSealData> data(ItemStack stack) {
        return Optional.ofNullable(stack.get(DataComponentRegistry.CYLINDER_SEAL_DATA.get()));
    }

    private static int charges(ItemStack stack) {
        return data(stack).map(CylinderSealData::charges).orElse(0);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return data(stack).isPresent() && charges(stack) < CylinderSealData.MAX_CHARGES;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(charges(stack) * 13.0F / CylinderSealData.MAX_CHARGES);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return BAR_COLOR;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        Optional<CylinderSealData> data = data(stack);
        if (data.isEmpty()) {
            return;
        }
        adder.accept(Component.translatable("tooltip.principiamagica.cylinder_seal.attunement", data.get().attunement().displayName())
                .withStyle(ChatFormatting.GRAY));
        adder.accept(Component.translatable("tooltip.principiamagica.cylinder_seal.charges", data.get().charges(), CylinderSealData.MAX_CHARGES)
                .withStyle(ChatFormatting.GOLD));
        adder.accept(Component.translatable("tooltip.principiamagica.cylinder_seal.probe").withStyle(ChatFormatting.DARK_GRAY));
        adder.accept(Component.translatable("tooltip.principiamagica.cylinder_seal.crumble").withStyle(ChatFormatting.DARK_GRAY));
    }
}
