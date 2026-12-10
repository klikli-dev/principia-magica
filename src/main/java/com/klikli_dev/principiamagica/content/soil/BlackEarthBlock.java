// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.soil;

import com.klikli_dev.principiamagica.registry.BlockRegistry;
import com.mojang.serialization.MapCodec;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.ItemAbility;
import org.jspecify.annotations.Nullable;

/**
 * Black earth, Kemet soil: dirt imbued with a Loam core at the Imbuing Trough. A hoe tills it into
 * {@link BlackEarthFarmlandBlock} instead of plain farmland, under the same open-sky condition as vanilla tilling.
 */
public class BlackEarthBlock extends Block {
    public static final MapCodec<BlackEarthBlock> CODEC = simpleCodec(BlackEarthBlock::new);

    public BlackEarthBlock(BlockBehaviour.Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    public @Nullable BlockState getToolModifiedState(BlockState state, UseOnContext context, ItemAbility itemAbility, boolean simulate) {
        if (itemAbility == ItemAbilities.HOE_TILL && context.getItemInHand().canPerformAction(itemAbility) && HoeItem.onlyIfAirAbove(context)) {
            return BlockRegistry.BLACK_EARTH_FARMLAND.get().defaultBlockState();
        }
        return super.getToolModifiedState(state, context, itemAbility, simulate);
    }
}
