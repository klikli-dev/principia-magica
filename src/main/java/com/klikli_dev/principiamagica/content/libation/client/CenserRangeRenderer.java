// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jspecify.annotations.Nullable;

/**
 * Draws the area a censer affects, when its player shift-right-clicks it: the box the crops are grown in and the players are
 * regenerated in, drawn the way the golem work area is. It stays a few seconds, then vanishes. Only the player who asked sees it.
 */
public final class CenserRangeRenderer {

    /**
     * How long the area stays, in ticks.
     */
    public static final int SHOW_TICKS = 80;
    private static final int FADE_IN_TICKS = 4;
    private static final int FADE_OUT_TICKS = 20;
    /**
     * The vertical reach of the crop growth around the censer, see {@code CenserBlockEntity}.
     */
    private static final int CROP_REACH = 2;
    private static final int COLOR = 0xFFC36B;

    private static MultiBufferSource.@Nullable BufferSource buffers;
    @Nullable
    private static BlockPos center;
    private static int radius;
    @Nullable
    private static ResourceKey<Level> dimension;
    private static double shownAt;

    private CenserRangeRenderer() {
    }

    /**
     * Shows the area of the censer at the position, replacing an area that is still showing.
     *
     * @param pos    the position of the censer.
     * @param radius the effect radius of the censer in blocks.
     */
    public static void show(BlockPos pos, int radius) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        center = pos.immutable();
        CenserRangeRenderer.radius = radius;
        dimension = level.dimension();
        shownAt = level.getGameTime();
    }

    public static void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (center == null) {
            return;
        }
        if (level == null || !level.dimension().equals(dimension)) {
            center = null;
            return;
        }

        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double age = level.getGameTime() + partialTick - shownAt;
        if (age < 0.0 || age >= SHOW_TICKS) {
            center = null;
            return;
        }
        float alpha = (float) Math.min(Math.min(1.0, age / FADE_IN_TICKS), Math.min(1.0, (SHOW_TICKS - age) / FADE_OUT_TICKS));

        if (buffers == null) {
            buffers = WorkplaceGeometry.newBufferSource();
        }
        Vec3 camera = minecraft.gameRenderer.getMainCamera().position();
        WorkplaceGeometry geometry = new WorkplaceGeometry(buffers, event.getPoseStack().last(), camera);
        double time = level.getGameTime() + partialTick;
        float pulse = WorkplaceGeometry.pulse(time, 0.12, 0.7F);

        AABB box = new AABB(
                center.getX() - radius, center.getY() - CROP_REACH, center.getZ() - radius,
                center.getX() + radius + 1, center.getY() + CROP_REACH + 1, center.getZ() + radius + 1
        ).inflate(0.01);
        geometry.boxFaces(box, WorkplaceGeometry.argb(COLOR, alpha * 0.06F * pulse));
        geometry.boxEdges(box, WorkplaceGeometry.argb(COLOR, alpha * pulse));

        buffers.endBatch();
    }
}
