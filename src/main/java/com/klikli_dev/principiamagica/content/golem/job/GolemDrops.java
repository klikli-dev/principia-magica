// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.content.golem.spec.AxiomEffects;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public final class GolemDrops {

    private GolemDrops() {
    }

    /**
     * Removes the block without spawning its drops, returning the drops that the block would have produced
     * for the harvester's tool. A null harvester uses an empty hand.
     */
    public static List<ItemStack> breakBlock(ServerLevel level, @Nullable LivingEntity harvester, BlockPos pos, BlockState state) {
        if (WardedBlocksData.isWarded(level, pos)) {
            Direction face = harvester == null ? Direction.UP : WardedBlocksData.faceFromEntity(harvester, pos);
            WardedBlocksData.onWardStopped(level, pos, face, WardedBlocksData.faceCenter(pos, face));
            return List.of();
        }
        ItemStack tool = harvester == null || harvester instanceof Player
                ? ItemStack.EMPTY : harvester.getMainHandItem();
        List<ItemStack> drops = Block.getDrops(state, level, pos, null, harvester, tool);
        level.destroyBlock(pos, false, harvester, 512);
        return drops;
    }

    /**
     * Sap yield of the golem's axiom: the harvested block may give one extra unit of its main drop, the first drop that is neither a seed
     * nor a sapling. The chance is {@link AxiomEffects#sapChance}, rolled once per harvested block.
     *
     * @return the drops, with the extra unit added if the roll succeeds. A new list, the given one is not changed.
     */
    public static List<ItemStack> withSapYield(GolemEntity golem, List<ItemStack> drops) {
        List<ItemStack> result = new ArrayList<>(drops);
        double chance = AxiomEffects.sapChance(golem.getSpec());
        if (chance <= 0.0) {
            return result;
        }

        ItemStack main = drops.stream()
                .filter(stack -> !stack.isEmpty() && !stack.is(ItemTags.VILLAGER_PLANTABLE_SEEDS) && !stack.is(ItemTags.SAPLINGS))
                .findFirst()
                .orElse(null);
        if (main != null && golem.getRandom().nextDouble() < chance) {
            result.add(main.copyWithCount(1));
        }

        return result;
    }

    /**
     * Puts the drops into the golem's hand. Whatever does not fit is dropped at pos.
     */
    public static void collect(ServerLevel level, GolemEntity golem, BlockPos pos, List<ItemStack> drops) {
        for (ItemStack stack : drops) {
            ItemStack remaining = golem.insertCarried(stack);
            if (!remaining.isEmpty()) {
                Block.popResource(level, pos, remaining);
            }
        }
    }
}
