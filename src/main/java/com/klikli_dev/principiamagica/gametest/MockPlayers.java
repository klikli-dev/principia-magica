// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestListener;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.lang.reflect.Field;
import java.util.UUID;

/**
 * The mock players of the game tests. A golem tracked by a mock player sends its animations to it, so the mock player's connection is configured
 * as a NeoForge client's connection is, with every payload of the mods, so that the packets of the mods can be sent to it. A mock player is
 * discarded when its test passes or fails, so a player of an earlier test does not track the golems of a later one.
 */
public final class MockPlayers {

    private MockPlayers() {
    }

    /**
     * A creative mock player in the level, as the helper's own mock player is.
     */
    public static ServerPlayer serverPlayer(GameTestHelper helper) {
        return serverPlayer(helper, GameType.CREATIVE);
    }

    /**
     * A mock player in the level, in the given game mode, with a connection that accepts the payloads of the mods.
     */
    public static ServerPlayer serverPlayer(GameTestHelper helper, GameType gameType) {
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "test-mock-player"), false);
        ServerPlayer player = new ServerPlayer(helper.getLevel().getServer(), helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {
            @Override
            public GameType gameMode() {
                return gameType;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        helper.getLevel().getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        discardWhenTestEnds(helper, player);
        return player;
    }

    /**
     * Makes a player that the test built itself into a mock player: its connection is negotiated, and it is discarded when the test ends.
     */
    public static void adopt(GameTestHelper helper, ServerPlayer player) {
        NetworkRegistry.configureMockConnection(player.connection.getConnection());
        discardWhenTestEnds(helper, player);
    }

    /**
     * Runs {@code action} when the test passes or fails, so server-wide state created by a test helper does not leak into later tests.
     */
    public static void onTestEnd(GameTestHelper helper, Runnable action) {
        testInfo(helper).addListener(new GameTestListener() {
            @Override
            public void testStructureLoaded(GameTestInfo testInfo) {
            }

            @Override
            public void testPassed(GameTestInfo testInfo, GameTestRunner runner) {
                action.run();
            }

            @Override
            public void testFailed(GameTestInfo testInfo, GameTestRunner runner) {
                action.run();
            }

            @Override
            public void testAddedForRerun(GameTestInfo original, GameTestInfo copy, GameTestRunner runner) {
            }
        });
    }

    private static void discardWhenTestEnds(GameTestHelper helper, ServerPlayer player) {
        onTestEnd(helper, player::discard);
    }

    /**
     * The helper keeps its test info privately, and the test info is the only place where a test's end is announced.
     */
    private static GameTestInfo testInfo(GameTestHelper helper) {
        try {
            Field field = GameTestHelper.class.getDeclaredField("testInfo");
            field.setAccessible(true);
            return (GameTestInfo) field.get(helper);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("The gametest helper does not expose its test info", exception);
        }
    }
}
