// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery;

import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The placement context of a ghost-placed water clock or ring. Its horizontal direction is chosen by the placement instead of the player's look, so the
 * block's own placement state faces the orrery for a ghost spot and the player for a free placement.
 */
public class OrreryPlaceContext extends BlockPlaceContext {

    private Direction horizontal = Direction.NORTH;

    public OrreryPlaceContext(Player player, InteractionHand hand, ItemStack stack, BlockHitResult hit, Direction horizontal) {
        super(player, hand, stack, hit);
        this.horizontal = horizontal;
    }

    @Override
    public Direction getHorizontalDirection() {
        return this.horizontal;
    }
}
