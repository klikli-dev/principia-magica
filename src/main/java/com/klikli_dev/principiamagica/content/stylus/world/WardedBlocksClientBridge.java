// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;

import java.util.List;

/**
 * Keeps common code free of client class references. The client installs its ward cache and effect handlers here on
 * startup; on a dedicated server the no-op defaults stay in place.
 */
public final class WardedBlocksClientBridge {

    public interface WardLookup {
        boolean isWarded(BlockPos pos);
    }

    public interface SyncReceiver {
        void receive(ChunkPos chunk, boolean snapshot, List<BlockPos> added, List<BlockPos> removed);
    }

    public interface HitReceiver {
        void receive(BlockPos pos, Direction face, float localX, float localY, float localZ);
    }

    private static WardLookup wardLookup = pos -> false;
    private static SyncReceiver syncReceiver = (chunk, snapshot, added, removed) -> {
    };
    private static HitReceiver hitReceiver = (pos, face, localX, localY, localZ) -> {
    };

    private WardedBlocksClientBridge() {
    }

    public static void install(WardLookup lookup, SyncReceiver sync, HitReceiver hit) {
        wardLookup = lookup;
        syncReceiver = sync;
        hitReceiver = hit;
    }

    public static boolean isWarded(BlockPos pos) {
        return wardLookup.isWarded(pos);
    }

    public static void receiveSync(ChunkPos chunk, boolean snapshot, List<BlockPos> added, List<BlockPos> removed) {
        syncReceiver.receive(chunk, snapshot, added, removed);
    }

    public static void receiveHit(BlockPos pos, Direction face, float localX, float localY, float localZ) {
        hitReceiver.receive(pos, face, localX, localY, localZ);
    }
}
