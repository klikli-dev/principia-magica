// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class GlazedLampGameTests {

    private static final BlockPos LAMP = new BlockPos(3, 2, 3);
    private static final int LIT_LIGHT = 12;

    /**
     * A placed lamp starts lit. A right-click with an empty hand switches it off, and an unlit lamp emits no light. The next
     * right-click switches it on again at its light level.
     */
    public static void glazedLampRightClickToggles(GameTestHelper helper) {
        helper.setBlock(LAMP, BlockRegistry.GLAZED_LAMP.get().defaultBlockState());
        Player player = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(helper.getBlockState(LAMP).getValue(BlockStateProperties.LIT), "A placed lamp should start lit");
        helper.assertTrue(helper.getBlockState(LAMP).getLightEmission() == LIT_LIGHT,
                "A lit lamp should emit its light level, got " + helper.getBlockState(LAMP).getLightEmission());

        clickLamp(helper, player);
        helper.assertTrue(!helper.getBlockState(LAMP).getValue(BlockStateProperties.LIT), "A right-click should switch the lamp off");
        helper.assertTrue(helper.getBlockState(LAMP).getLightEmission() == 0,
                "An unlit lamp should emit no light, got " + helper.getBlockState(LAMP).getLightEmission());

        clickLamp(helper, player);
        helper.assertTrue(helper.getBlockState(LAMP).getValue(BlockStateProperties.LIT), "A second right-click should switch the lamp on again");
        helper.assertTrue(helper.getBlockState(LAMP).getLightEmission() == LIT_LIGHT,
                "A lit lamp should emit its light level again, got " + helper.getBlockState(LAMP).getLightEmission());
        helper.succeed();
    }

    /**
     * Clicks the lamp with an empty hand, the way the block takes a use with nothing in hand.
     */
    private static InteractionResult clickLamp(GameTestHelper helper, Player player) {
        BlockPos clicked = helper.absolutePos(LAMP);
        var hit = new BlockHitResult(Vec3.atCenterOf(clicked), Direction.NORTH, clicked, false);
        BlockState state = helper.getLevel().getBlockState(clicked);
        return state.useWithoutItem(helper.getLevel(), player, hit);
    }
}