// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

import java.util.UUID;

/**
 * The mock players of the game tests. A mock player stays in the level after its test, so later tests of the batch are sent its packets: a golem
 * tracked by it sends its animations to it. Its connection is therefore configured as a NeoForge client's connection is, with every payload of the
 * mods, so that the packets of the mods can be sent to it.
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
        return player;
    }
}
