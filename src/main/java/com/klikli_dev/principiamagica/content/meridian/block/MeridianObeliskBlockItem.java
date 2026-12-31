// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

/**
 * Places an obelisk block. Using the same item on any cell of a matching stack extends the stack above its top cell,
 * as scaffolding does.
 */
public class MeridianObeliskBlockItem extends BlockItem {

    public MeridianObeliskBlockItem(Block block, Properties properties) {
        super(block, properties);
    }

    @Override
    public @Nullable BlockPlaceContext updatePlacementContext(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos clickedPos = context.getClickedPos();
        BlockState clickedState = level.getBlockState(clickedPos);
        if (!clickedState.is(this.getBlock())) {
            return context;
        }

        BlockPos.MutableBlockPos cursor = clickedPos.mutable();
        while (cursor.getY() < level.getMaxY() && level.getBlockState(cursor.above()).is(this.getBlock())) {
            cursor.move(Direction.UP);
        }

        BlockPos target = cursor.above();
        if (target.getY() >= level.getMaxY() || !level.isInWorldBounds(target)) {
            return null;
        }
        BlockPlaceContext atTarget = BlockPlaceContext.at(context, target, Direction.UP);
        return atTarget.canPlace() ? atTarget : null;
    }
}
