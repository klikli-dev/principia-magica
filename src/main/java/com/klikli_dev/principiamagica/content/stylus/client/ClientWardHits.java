// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageWardHitRequest;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Client-side trigger and throttling for the ward hit flare. The attacker renders the flare locally at once and asks
 * the server to broadcast it to nearby players; remote hits arrive through the ward hit payload.
 */
public final class ClientWardHits {

    private static final int LOCAL_COOLDOWN_TICKS = 8;

    private static final Map<BlockPos, Long> LAST_LOCAL_HIT = new HashMap<>();

    private ClientWardHits() {
    }

    public static void onLocalBlockHit(ClientLevel level, BlockPos pos, Direction face, @Nullable HitResult hitResult) {
        long gameTime = level.getGameTime();
        Long last = LAST_LOCAL_HIT.get(pos);
        if (last != null && gameTime - last < LOCAL_COOLDOWN_TICKS) {
            return;
        }
        LAST_LOCAL_HIT.put(pos.immutable(), gameTime);
        if (LAST_LOCAL_HIT.size() > 4096) {
            LAST_LOCAL_HIT.entrySet().removeIf(entry -> gameTime - entry.getValue() > 200);
        }
        Vec3 hit = hitResult instanceof BlockHitResult blockHit && blockHit.getBlockPos().equals(pos)
                ? blockHit.getLocation()
                : Vec3.atCenterOf(pos).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        float localX = (float) Mth.clamp(hit.x - pos.getX(), 0.0, 1.0);
        float localY = (float) Mth.clamp(hit.y - pos.getY(), 0.0, 1.0);
        float localZ = (float) Mth.clamp(hit.z - pos.getZ(), 0.0, 1.0);
        StylusPulseRenderer.addWardHit(pos, face, localX, localY, localZ);
        Networking.sendToServer(MessageWardHitRequest.of(pos, face, localX, localY, localZ));
    }

    public static void receiveRemote(BlockPos pos, Direction face, float localX, float localY, float localZ) {
        StylusPulseRenderer.addWardHit(pos, face, localX, localY, localZ);
    }

    public static void reset() {
        LAST_LOCAL_HIT.clear();
    }

    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        reset();
    }

    public static void onClone(ClientPlayerNetworkEvent.Clone event) {
        reset();
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            reset();
        }
    }
}
