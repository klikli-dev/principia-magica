// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.farming.crop;

import com.klikli_dev.principiamagica.content.golem.job.GolemDrops;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Optional;

public class NetherWartHandler implements CropHandler {

    @Override
    public int priority() {
        return 0;
    }

    @Override
    public boolean canHandle(BlockState state) {
        return state.getBlock() instanceof NetherWartBlock;
    }

    @Override
    public boolean isHarvestable(ServerLevel level, BlockPos pos, BlockState state) {
        return !WardedBlocksData.isWarded(level, pos)
                && state.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE;
    }

    @Override
    public HarvestResult harvest(ServerLevel level, BlockPos pos, BlockState state, LivingEntity harvester) {
        if (WardedBlocksData.isWarded(level, pos)) {
            return new HarvestResult(List.of(), false);
        }
        List<ItemStack> drops = GolemDrops.breakBlock(level, harvester, pos, state);
        return new HarvestResult(drops, true);
    }

    @Override
    public Optional<Item> seedFor(ServerLevel level, BlockPos pos, BlockState state) {
        ItemStack seed = state.getCloneItemStack(level, pos, false);
        return seed.isEmpty() ? Optional.empty() : Optional.of(seed.getItem());
    }
}
