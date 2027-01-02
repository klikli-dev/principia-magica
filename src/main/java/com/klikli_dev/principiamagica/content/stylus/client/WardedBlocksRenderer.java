// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceGeometry;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.item.StylusLightMode;
import com.klikli_dev.principiamagica.content.stylus.lens.StylusLensKind;
import com.klikli_dev.principiamagica.content.stylus.world.WardedBlocksData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jspecify.annotations.Nullable;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

/**
 * While the local player holds a Casting Stylus with the Warding lens active, draws a subtle gently pulsing lunar
 * silver-blue frame per visible face of nearby warded blocks, always on the full 1x1x1 block cube and fading with
 * distance. Only the chunks around the camera are visited, never the whole synced ward cache. Neighbor visibility is
 * cached and recomputed only when a neighbor's state or warded status changes.
 */
public final class WardedBlocksRenderer {

    private static final int OUTLINE_COLOR = StylusLightMode.LUNAR.color();
    private static final Direction[] DIRECTIONS = Direction.values();
    private static final BlockPos.MutableBlockPos CURSOR = new BlockPos.MutableBlockPos();
    private static final Map<BlockPos, CachedVisibility> CACHE = new HashMap<>();
    private static long frameCounter;
    private static @Nullable ClientLevel cachedLevel;

    private static final class CachedVisibility {
        final boolean[] faceVisible = new boolean[6];
        final boolean[] neighborWarded = new boolean[6];
        final BlockState[] neighborStates = new BlockState[6];
        long lastSeenFrame;
    }

    private static MultiBufferSource.@Nullable BufferSource buffers;

    private WardedBlocksRenderer() {
    }

    public static void reset() {
        CACHE.clear();
        cachedLevel = null;
    }

    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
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

    public static void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null) {
            return;
        }
        if (level != cachedLevel) {
            CACHE.clear();
            cachedLevel = level;
        }
        ItemStack stylus = CastingStylusData.heldStylus(player);
        if (stylus == null || CastingStylusData.activeLens(stylus).orElse(null) != StylusLensKind.WARDING) {
            return;
        }
        if (!ClientWardedBlocks.hasAny()) {
            return;
        }
        if (buffers == null) {
            buffers = WorkplaceGeometry.newBufferSource();
        }
        frameCounter++;
        if (frameCounter % 120 == 0) {
            pruneCache();
        }
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float time = level.getGameTime() + partialTick;
        float pulse = WorkplaceGeometry.pulse(time, 0.10, 0.80F);
        Vec3 camera = minecraft.gameRenderer.getMainCamera().position();
        WorkplaceGeometry geometry = new WorkplaceGeometry(buffers, event.getPoseStack().last(), camera);
        double maxThickness = 0.35 * WardFaceGeometry.FULL_FACE_SPAN;

        ClientWardedBlocks.forEachInRange(camera, ClientWardedBlocks.FADE_END, pos -> {
            float fade = ClientWardedBlocks.distanceFade(pos, camera);
            if (fade <= 0.0F) {
                return;
            }
            BlockState state = level.getBlockState(pos);
            if (WardedBlocksData.isWardClearingState(state)) {
                return;
            }
            CachedVisibility visibility = CACHE.computeIfAbsent(pos, ignored -> new CachedVisibility());
            visibility.lastSeenFrame = frameCounter;
            updateVisibility(level, pos, visibility);
            double ox = pos.getX();
            double oy = pos.getY();
            double oz = pos.getZ();
            double dx = ox + 0.5 - camera.x;
            double dy = oy + 0.5 - camera.y;
            double dz = oz + 0.5 - camera.z;
            double thickness = Math.min(Math.max(0.02, Math.min(0.12, Math.sqrt(dx * dx + dy * dy + dz * dz) * 0.006)),
                    maxThickness);
            if (thickness <= 0.0) {
                return;
            }
            int color = WorkplaceGeometry.argb(OUTLINE_COLOR, 0.9F * pulse * fade);
            for (Direction direction : DIRECTIONS) {
                int faceIndex = direction.ordinal();
                if (!visibility.faceVisible[faceIndex]) {
                    continue;
                }
                double[] corners = WardFaceGeometry.fullFaceCorners(direction);
                Vec3[] axes = WardFaceGeometry.faceAxes(direction);
                double uxT = axes[0].x * thickness;
                double uyT = axes[0].y * thickness;
                double uzT = axes[0].z * thickness;
                double vxT = axes[1].x * thickness;
                double vyT = axes[1].y * thickness;
                double vzT = axes[1].z * thickness;
                double p00x = ox + corners[0];
                double p00y = oy + corners[1];
                double p00z = oz + corners[2];
                double p10x = ox + corners[3];
                double p10y = oy + corners[4];
                double p10z = oz + corners[5];
                double p11x = ox + corners[6];
                double p11y = oy + corners[7];
                double p11z = oz + corners[8];
                double p01x = ox + corners[9];
                double p01y = oy + corners[10];
                double p01z = oz + corners[11];
                // Mitered trapezoid strip per edge, so the four strips meet without overlap or gaps.
                geometry.glowFrameQuad(
                        p00x, p00y, p00z, p10x, p10y, p10z,
                        p10x - uxT + vxT, p10y - uyT + vyT, p10z - uzT + vzT,
                        p00x + uxT + vxT, p00y + uyT + vyT, p00z + uzT + vzT, color);
                geometry.glowFrameQuad(
                        p10x, p10y, p10z, p11x, p11y, p11z,
                        p11x - uxT - vxT, p11y - uyT - vyT, p11z - uzT - vzT,
                        p10x - uxT + vxT, p10y - uyT + vyT, p10z - uzT + vzT, color);
                geometry.glowFrameQuad(
                        p11x, p11y, p11z, p01x, p01y, p01z,
                        p01x + uxT - vxT, p01y + uyT - vyT, p01z + uzT - vzT,
                        p11x - uxT - vxT, p11y - uyT - vyT, p11z - uzT - vzT, color);
                geometry.glowFrameQuad(
                        p01x, p01y, p01z, p00x, p00y, p00z,
                        p00x + uxT + vxT, p00y + uyT + vyT, p00z + uzT + vzT,
                        p01x + uxT - vxT, p01y + uyT - vyT, p01z + uzT - vzT, color);
            }
        });
        buffers.endBatch();
    }

    private static void updateVisibility(ClientLevel level, BlockPos pos, CachedVisibility visibility) {
        for (Direction direction : DIRECTIONS) {
            int index = direction.ordinal();
            CURSOR.setWithOffset(pos, direction);
            BlockState neighbor = level.getBlockState(CURSOR);
            boolean neighborWarded = !WardedBlocksData.isWardClearingState(neighbor) && ClientWardedBlocks.isWarded(CURSOR);
            if (neighbor == visibility.neighborStates[index] && neighborWarded == visibility.neighborWarded[index]) {
                continue;
            }
            visibility.neighborStates[index] = neighbor;
            visibility.neighborWarded[index] = neighborWarded;
            visibility.faceVisible[index] = WardFaceGeometry.isFullFaceVisible(level, CURSOR, neighbor, neighborWarded, direction);
        }
    }

    private static void pruneCache() {
        Iterator<Map.Entry<BlockPos, CachedVisibility>> iterator = CACHE.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<BlockPos, CachedVisibility> entry = iterator.next();
            if (entry.getValue().lastSeenFrame < frameCounter - 4 || !ClientWardedBlocks.isWarded(entry.getKey())) {
                iterator.remove();
            }
        }
    }
}
