// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lamp;

import com.klikli_dev.principiamagica.client.tooltip.StackTooltipItem;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * The item of the glazed lamp. All lamps share this one item, so its name is the name of the lamp's type: the extra principles of the
 * stack name it, see {@link LampType}. An anvil name still wins, as on any item.
 * <p>
 * The tooltip of a lamp is its type's one function line, see {@link LampType#tooltipKey}. It shows no extra principles and no
 * principle line, so the tooltip names no principle.
 */
public class GlazedLampItem extends BlockItem implements StackTooltipItem {

    public GlazedLampItem(Block block, Item.Properties properties) {
        super(block, properties.useBlockDescriptionPrefix());
    }

    @Override
    public Component getName(ItemStack stack) {
        return LampType.of(stack.get(DataComponentRegistry.IMBUEMENT.get())).title();
    }

    @Override
    public String summaryKey(ItemStack stack) {
        return LampType.of(stack.get(DataComponentRegistry.IMBUEMENT.get())).tooltipKey();
    }

    @Override
    public boolean showsImbuementLines(ItemStack stack) {
        return false;
    }
}
