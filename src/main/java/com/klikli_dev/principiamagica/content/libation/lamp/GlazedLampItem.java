// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lamp;

import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/**
 * The item of the glazed lamp. All lamps share this one item, so its name is the name of the lamp's type: the extra principles of the
 * stack name it, see {@link LampType}. An anvil name still wins, as on any item.
 */
public class GlazedLampItem extends BlockItem {

    public GlazedLampItem(Block block, Item.Properties properties) {
        super(block, properties.useBlockDescriptionPrefix());
    }

    @Override
    public Component getName(ItemStack stack) {
        return LampType.of(stack.get(DataComponentRegistry.IMBUEMENT.get())).title();
    }
}
