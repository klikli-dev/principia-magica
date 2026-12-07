// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.relic;

import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;

import java.util.function.Consumer;

/**
 * A Principia find from excavation: an encrusted relic. Its payload is hidden in the {@code principiamagica:relic_payload} component, see
 * {@link RelicPayload}, and is revealed when the relic is dried on the Drying Slab.
 * <p>
 * The tooltip says only that the crust must be dried. It never shows the payload.
 */
public class EncrustedRelicItem extends Item {

    public static final int STACK_SIZE = 16;

    public EncrustedRelicItem(Properties properties) {
        super(properties);
    }

    /**
     * @return an encrusted relic holding the payload.
     */
    public static ItemStack create(RelicPayload payload) {
        ItemStack stack = new ItemStack(ItemRegistry.ENCRUSTED_RELIC.get());
        stack.set(DataComponentRegistry.RELIC_PAYLOAD.get(), payload);
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> adder, TooltipFlag flag) {
        adder.accept(Component.translatable("tooltip.principiamagica.encrusted_relic").withStyle(ChatFormatting.GRAY));
    }
}
