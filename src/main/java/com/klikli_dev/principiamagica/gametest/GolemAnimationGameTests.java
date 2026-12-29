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
import net.minecraft.world.phys.Vec3;

import java.util.Set;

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

    /**
     * The mock player stands in range of the golem. The golem is lifted above a section boundary and falls back through it: that change is when
     * the tracking adds the players in range, and the golem's swings afterwards must reach the mock player's connection, where nothing is refused.
     * The golem stays above its platform, so the test does not depend on chunks outside it.
     */
    public static void swingReachesTrackingMockPlayer(GameTestHelper helper) {
        GolemEntity golem = helper.spawn(EntityTypeRegistry.GOLEM.get(), new BlockPos(1, 2, 1));
        ServerPlayer player = MockPlayers.serverPlayer(helper);
        Vec3 near = helper.absoluteVec(new Vec3(3.5, 2, 1.5));
        player.teleportTo(helper.getLevel(), near.x, near.y, near.z, Set.of(), 0F, 0F, false);
        // The mock player is not ticked, so its chunk view, which the tracking uses, is refreshed as the server does on a move
        helper.getLevel().getChunkSource().chunkMap.move(player);
        helper.runAfterDelay(10, () -> {
            // Relative y 14 is above the section boundary at absolute y -48, which is relative y 12 here
            Vec3 up = helper.absoluteVec(new Vec3(1.5, 14, 1.5));
            golem.snapTo(up.x, up.y, up.z, golem.getYRot(), golem.getXRot());
        });

        // The tracking follows the server's own schedule, so the test checks each tick until it holds. Once the mock player tracks the golem,
        // every later check swings its arm, and each swing must reach the mock player's connection.
        boolean[] tracked = {false};
        int[] swings = {0};
        for (int tick = 12; tick <= 178; tick += 2) {
            helper.runAfterDelay(tick, () -> {
                tracked[0] = tracked[0] || helper.getLevel().getChunkSource().chunkMap.isTrackedByAnyPlayer(golem);
                if (tracked[0]) {
                    golem.swingWorkArm();
                    swings[0]++;
                }
            });
        }
        helper.runAfterDelay(180, () -> {
            helper.assertTrue(tracked[0], "The mock player should track the golem by tick 180: golem at " + golem.position()
                    + ", player at " + player.position());
            helper.assertTrue(swings[0] > 0, "The golem should swing at the tracking mock player");
            helper.succeed();
        });
    }
}
