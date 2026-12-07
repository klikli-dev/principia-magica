// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.seal;

import com.klikli_dev.principiamagica.content.chain.KaChargeable;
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
 * open gap of the note at once, see {@code DeskActions#seal}. It recharges with Ka at the Imbuing Trough, see {@link KaChargeable}.
 * <p>
 * Used in the hand it does nothing. The attunement and the charges are kept in {@link DataComponentRegistry#CYLINDER_SEAL_DATA}.
 */
public class CylinderSealItem extends Item implements KaChargeable {

    /**
     * The Ka that one charge takes at the Imbuing Trough: a libation of clay, Sap and Silt, see the recharge recipe.
     */
    public static final int KA_PER_CHARGE = 100;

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
        ItemStack stack = new ItemStack(ItemRegistry.CYLINDER_SEAL.get());
        stack.set(DataComponentRegistry.CYLINDER_SEAL_DATA.get(), CylinderSealData.full(attunement));
        return stack;
    }

    /**
     * @return the attunement and charges of the seal, empty if the stack is not a cylinder seal.
     */
    public static Optional<CylinderSealData> data(ItemStack stack) {
        return Optional.ofNullable(stack.get(DataComponentRegistry.CYLINDER_SEAL_DATA.get()));
    }

    @Override
    public int getCharges(ItemStack stack) {
        return data(stack).map(CylinderSealData::charges).orElse(0);
    }

    @Override
    public int getMaxCharges(ItemStack stack) {
        return CylinderSealData.MAX_CHARGES;
    }

    @Override
    public ItemStack withCharges(ItemStack stack, int charges) {
        ItemStack copy = stack.copy();
        data(copy).ifPresent(data -> copy.set(DataComponentRegistry.CYLINDER_SEAL_DATA.get(), data.withCharges(charges)));
        return copy;
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return data(stack).isPresent() && getCharges(stack) < CylinderSealData.MAX_CHARGES;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(getCharges(stack) * 13.0F / CylinderSealData.MAX_CHARGES);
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
        if (data.get().charges() < CylinderSealData.MAX_CHARGES) {
            adder.accept(Component.translatable("tooltip.principiamagica.cylinder_seal.recharge", KA_PER_CHARGE)
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
    }
}
