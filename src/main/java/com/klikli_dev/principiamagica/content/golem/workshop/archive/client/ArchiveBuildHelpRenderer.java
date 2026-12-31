// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive.client;

import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jspecify.annotations.Nullable;

/**
 * Draws the translucent outlines of the missing archive wall positions, with a very faint fill.
 */
public final class ArchiveBuildHelpRenderer {

    private static final int GHOST_RGB = 0xCFE8FF;
    private static final float EDGE_ALPHA = 0.72F;
    private static final float FILL_ALPHA = 0.10F;

    private MultiBufferSource.@Nullable BufferSource buffers;

    public void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        if (ArchiveBuildHelpClient.ghosts().isEmpty()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null || minecraft.options.hideGui) {
            return;
        }
        Vec3 camera = minecraft.gameRenderer.getMainCamera().position();
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        double time = level.getGameTime() + partialTick;
        MultiBufferSource.BufferSource source = this.buffers();
        WorkplaceGeometry geometry = new WorkplaceGeometry(source, event.getPoseStack().last(), camera);
        float pulse = WorkplaceGeometry.pulse(time, 0.2, 0.65F);
        for (BlockPos pos : ArchiveBuildHelpClient.ghosts()) {
            AABB box = new AABB(pos);
            geometry.boxFaces(box.deflate(0.004), WorkplaceGeometry.argb(GHOST_RGB, FILL_ALPHA * pulse));
            geometry.boxEdges(box.inflate(0.003), WorkplaceGeometry.argb(GHOST_RGB, EDGE_ALPHA * pulse));
        }
        source.endBatch();
    }

    private MultiBufferSource.BufferSource buffers() {
        if (this.buffers == null) {
            this.buffers = WorkplaceGeometry.newBufferSource();
        }
        return this.buffers;
    }
}
