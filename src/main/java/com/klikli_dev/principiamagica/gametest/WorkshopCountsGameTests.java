// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.CraftableCounts;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshop;
import com.klikli_dev.principiamagica.content.golem.workshop.Workshops;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

import java.util.Optional;
import java.util.UUID;

/**
 * Gametests of the counting of workshops: each workshop is counted in the level its board is in, not in the overworld.
 */
public class WorkshopCountsGameTests {

    /**
     * A workshop whose board is in the nether has the nether as its level, an overworld board the overworld, and a workshop without a board none.
     */
    public static void countsFollowTheBoardsDimension(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel nether = server.getLevel(Level.NETHER);
        helper.assertTrue(nether != null, "The server should have a nether level");

        Workshop inNether = Workshop.empty(UUID.randomUUID()).withBoard(Optional.of(GlobalPos.of(Level.NETHER, new BlockPos(1, 2, 3))));
        Workshop inOverworld = Workshop.empty(UUID.randomUUID()).withBoard(Optional.of(GlobalPos.of(Level.OVERWORLD, new BlockPos(1, 2, 3))));
        helper.assertTrue(CraftableCounts.levelOf(server, inNether) == nether, "A workshop with a nether board should count in the nether");
        helper.assertTrue(CraftableCounts.levelOf(server, inOverworld) == server.overworld(), "A workshop with an overworld board should count in the overworld");
        helper.assertTrue(CraftableCounts.levelOf(server, Workshop.empty(UUID.randomUUID())) == null, "A workshop without a board has no level to count in");
        helper.succeed();
    }

    /**
     * A board open in the nether starts the count of its workshop on the next advance, so the workshop is counted and not skipped as if it were
     * in the overworld.
     */
    public static void openNetherBoardIsCounted(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        UUID viewer = UUID.randomUUID();
        Workshop inNether = Workshop.empty(UUID.randomUUID()).withBoard(Optional.of(GlobalPos.of(Level.NETHER, new BlockPos(1, 2, 3))));
        Workshops.of(helper.getLevel()).put(inNether);
        CraftableCounts.open(inNether.id(), viewer);
        try {
            CraftableCounts.advance(server, CraftableCounts.DEFAULT_BUDGET);
            helper.assertTrue(CraftableCounts.hasCounts(inNether.id()), "The open nether board's workshop should have been counted");
        } finally {
            CraftableCounts.close(inNether.id(), viewer);
            Workshops.of(helper.getLevel()).remove(inNether.id());
        }
        helper.succeed();
    }
}
