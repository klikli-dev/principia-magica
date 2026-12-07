// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.LevelReader;

/**
 * What the Sight reads from a block or an entity. The client and the server use these same rules, so the client shows what the server will read:
 * a block gives its clone stack, an item entity and an item frame their item, and any other entity its pick result.
 */
public final class SightTargets {

    private SightTargets() {
    }

    /**
     * @return the stack the block at the position gives when picked, empty for air.
     */
    public static ItemStack blockStack(LevelReader level, BlockPos pos) {
        return level.getBlockState(pos).getCloneItemStack(level, pos, false);
    }

    /**
     * @return the item the entity carries for the Sight, empty if it has none.
     */
    public static ItemStack entityStack(Entity entity) {
        ItemStack stack = switch (entity) {
            case ItemEntity item -> item.getItem();
            case ItemFrame frame -> frame.getItem();
            default -> entity.getPickResult();
        };
        return stack == null ? ItemStack.EMPTY : stack;
    }
}
