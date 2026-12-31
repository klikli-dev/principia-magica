// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive.client;

import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveIndexBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveSlateBlock;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveStructure;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.WorldPickMode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Client side building help for the Slate Archive: while the player holds an archive slate or index near an unfinished wall, keeps the
 * missing positions of the next valid rectangle for translucent outlines. The calculation runs on the client state and never talks to the
 * server.
 */
public final class ArchiveBuildHelpClient {

    /**
     * How far from the player an unfinished archive block may be to show its hints, in blocks.
     */
    public static final int NEAR = 6;

    private static List<BlockPos> ghosts = List.of();
    private static long lastScanTick = Long.MIN_VALUE;
    private static BlockPos lastScan = BlockPos.ZERO;

    private ArchiveBuildHelpClient() {
    }

    public static List<BlockPos> ghosts() {
        return ghosts;
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null || minecraft.screen != null || WorldPickMode.isActive()) {
            ghosts = List.of();
            return;
        }
        if (!held(player)) {
            ghosts = List.of();
            return;
        }
        long now = level.getGameTime();
        if (now == lastScanTick && player.blockPosition().equals(lastScan)) {
            return;
        }
        lastScanTick = now;
        lastScan = player.blockPosition();
        ghosts = findGhosts(level, player);
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        ghosts = List.of();
        lastScanTick = Long.MIN_VALUE;
    }

    private static boolean held(LocalPlayer player) {
        return isArchiveItem(player.getMainHandItem()) || isArchiveItem(player.getOffhandItem());
    }

    private static boolean isArchiveItem(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof BlockItem item
                && (item.getBlock() instanceof ArchiveSlateBlock || item.getBlock() instanceof ArchiveIndexBlock);
    }

    private static List<BlockPos> findGhosts(ClientLevel level, LocalPlayer player) {
        BlockPos center = player.blockPosition();
        BlockPos nearest = null;
        double best = Double.MAX_VALUE;
        for (int dy = -NEAR; dy <= NEAR; dy++) {
            for (int dz = -NEAR; dz <= NEAR; dz++) {
                for (int dx = -NEAR; dx <= NEAR; dx++) {
                    BlockPos pos = center.offset(dx, dy, dz);
                    if (!level.isLoaded(pos) || level.getBlockState(pos).isAir()) {
                        continue;
                    }
                    BlockState state = level.getBlockState(pos);
                    if (!(state.getBlock() instanceof ArchiveBlock) || state.getValue(ArchiveBlock.FORMED)) {
                        continue;
                    }
                    double distance = pos.distSqr(center);
                    if (distance < best) {
                        best = distance;
                        nearest = pos.immutable();
                    }
                }
            }
        }
        if (nearest == null) {
            return List.of();
        }
        BlockPos anchor = nearest;
        BlockState state = level.getBlockState(anchor);
        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        Direction right = facing.getCounterClockWise();
        ArchiveStructure.Grid grid = (x, y) -> {
            BlockPos pos = anchor.relative(right, x).above(y);
            if (!level.isLoaded(pos)) {
                return ArchiveStructure.Cell.EMPTY;
            }
            BlockState at = level.getBlockState(pos);
            if (!ArchiveBlock.isArchive(at, facing)) {
                return ArchiveStructure.Cell.EMPTY;
            }
            if (at.getValue(ArchiveBlock.FORMED)) {
                return ArchiveStructure.Cell.OTHER_WALL;
            }
            return at.getBlock() instanceof ArchiveIndexBlock ? ArchiveStructure.Cell.INDEX : ArchiveStructure.Cell.SLATE;
        };
        List<ArchiveStructure.Point> missing = ArchiveStructure.missing(grid, 0, 0);
        if (missing.isEmpty()) {
            return List.of();
        }
        List<BlockPos> result = new ArrayList<>(missing.size());
        for (ArchiveStructure.Point point : missing) {
            result.add(anchor.relative(right, point.x()).above(point.y()));
        }
        return List.copyOf(result);
    }
}
