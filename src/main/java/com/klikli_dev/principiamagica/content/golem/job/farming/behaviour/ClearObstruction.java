// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.farming.behaviour;

import net.minecraft.world.entity.item.ItemEntity;

import net.minecraft.world.item.Items;

import com.klikli_dev.principiamagica.content.golem.entity.GolemTask;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.job.GolemBreaking;
import com.klikli_dev.principiamagica.content.golem.job.GolemDrops;
import com.klikli_dev.principiamagica.content.golem.job.JobTargetBehaviour;
import com.klikli_dev.principiamagica.content.golem.job.farming.FarmingTargets;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * Removes grass, flowers and similar plants (tag {@code golem_clearable}) from the work area, so the soil above
 * can be planted or tilled. Their drops, e.g. seeds from grass, go into the golem's inventory.
 */
public class ClearObstruction extends JobTargetBehaviour {

    @Override
    protected GolemTask.TaskType taskType() {
        return GolemTask.TaskType.CLEAR;
    }

    @Override
    protected ItemStack displayItem(ServerLevel level, GolemEntity golem, BlockPos target) {
        return blockItem(level, target);
    }
    private static final int MAX_CLEAR_TICKS = 60;

    @Override
    protected boolean canAct(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return golem.getWorkplace(level).map(workplace -> FarmingTargets.canClear(level, workplace, pos)).orElse(false);
    }

    @Override
    protected @Nullable BlockPos breakingPos(ServerLevel level, GolemEntity golem, BlockPos pos) {
        return level.getBlockState(pos).getDestroySpeed(level, pos) > 0 ? pos : null;
    }

    @Override
    protected int breakTicks(ServerLevel level, GolemEntity golem, BlockPos pos) {
        int breakTicks = GolemBreaking.breakTicks(level, golem, pos, level.getBlockState(pos));
        return Math.min(MAX_CLEAR_TICKS, Math.max(this.baseWorkTicks(), breakTicks));
    }

    @Override
    protected void interact(ServerLevel level, GolemEntity golem, BlockPos pos) {
        if (WardedBlocksData.isWarded(level, pos)) {
            return;
        }
        BlockState state = level.getBlockState(pos);
        List<ItemStack> drops = GolemDrops.breakBlock(level, golem, pos, state);
        GolemDrops.collect(level, golem, pos, drops);
    }
}
