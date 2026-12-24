// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.entity.GolemEntity;
import com.klikli_dev.principiamagica.registry.EntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ChunkMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;

/**
 * Golem animations reach every player that tracks the golem. A mock player that is in the level and tracks a golem must not make the golem's
 * animation fail: the animation runs in the golem's tick, and a failure there crashes the test server.
 */
public class GolemAnimationGameTests {

    /**
     * A golem swings its work arm while a mock player in the level tracks it. The mock player is placed on the golem, so the golem's animation is
     * sent to it, as a player that stays in the level from an earlier test would be.
     */
    public static void golemSwingReachesMockPlayerInRange(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        player.setPos(golem.getX(), golem.getY(), golem.getZ());
        helper.getLevel().getChunkSource().move(player);
        helper.runAfterDelay(5, () -> {
            ChunkMap chunkMap = helper.getLevel().getChunkSource().chunkMap;
            helper.assertTrue(chunkMap.getPlayers(ChunkPos.containing(golem.blockPosition()), false).contains(player),
                    "The mock player should track the golem's chunk before the swing");
            golem.swingWorkArm();
            helper.succeed();
        });
    }
}
