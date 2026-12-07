// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic.ostracon;

import com.klikli_dev.principiamagica.content.chain.Chain;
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
 * An inscribed ostracon (formula): a single-use carved chain. At the Scribe's Desk it is poured in the offering slot, like a clay phial: it
 * fills the gaps its chain fits, or probes the selected gap otherwise. The pour uses it up, see {@code DeskActions}.
 * <p>
 * Used in the hand it does nothing. The chain is kept in {@link DataComponentRegistry#OSTRACON_CHAIN}, and the tooltip does not show it.
 */
public class FormulaOstraconItem extends Item {

    public static final int STACK_SIZE = 16;

    public FormulaOstraconItem(Properties properties) {
        super(properties);
    }

    /**
     * @return an ostracon carrying the chain.
     */
    public static ItemStack create(Chain chain) {
        ItemStack stack = new ItemStack(ItemRegistry.FORMULA_OSTRACON.get());
        stack.set(DataComponentRegistry.OSTRACON_CHAIN.get(), chain);
        return stack;
    }

    /**
     * @return the chain the ostracon carries, empty if the stack is not a formula ostracon.
     */
    public static Optional<Chain> chain(ItemStack stack) {
        return Optional.ofNullable(stack.get(DataComponentRegistry.OSTRACON_CHAIN.get()));
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        adder.accept(Component.translatable("tooltip.principiamagica.formula_ostracon").withStyle(ChatFormatting.GRAY));
    }
}
