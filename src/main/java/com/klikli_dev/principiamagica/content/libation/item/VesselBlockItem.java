// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.item;

import com.klikli_dev.principiamagica.client.principle.PrincipleTooltips;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * The item of a vessel. A vessel that is broken keeps its libation as the {@link DataComponentRegistry#STORED_LIBATION}
 * component, which the tooltip shows through {@link PrincipleTooltips}.
 */
public class VesselBlockItem extends BlockItem {

    public VesselBlockItem(Block block, Item.Properties properties) {
        super(block, properties.useBlockDescriptionPrefix());
    }
}
