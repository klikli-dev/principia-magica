// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery;

import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;

/**
 * The item of a water clock or astrolabe ring. When the server places it at a ghost spot, the placement context already carries the orrery-aware
 * facing and the exact mid-air position, so it goes straight into the normal {@link BlockItem#place} path instead of being re-wrapped from the
 * player's look. Normal placement against a block keeps the vanilla path.
 */
public class OrreryBlockItem extends BlockItem {

    public OrreryBlockItem(Block block, Item.Properties properties) {
        super(block, properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        if (context instanceof OrreryPlaceContext place) {
            return this.place(place);
        }
        return super.useOn(context);
    }
}
