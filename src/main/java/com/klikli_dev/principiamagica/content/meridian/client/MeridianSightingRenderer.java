// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.client;

import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceGeometry;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticAim;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.content.sight.ClientSight;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jspecify.annotations.Nullable;

/**
 * When the player holds the Copper Stylus (or has active Sight) and looks at any aimable {@link OpticNode},
 * draws a dashed brass sighting line showing the exact exit direction and a soft frame on the optic block.
 */
public final class MeridianSightingRenderer {

    private static final int SIGHT_COLOR = 0xA08347;
    private static final int LOCKED_COLOR = 0x59A69A;
    private static final int SLIPPED_COLOR = 0xE05A3A;
    private static final double LINE_LENGTH = 8.0;

    private static MultiBufferSource.@Nullable BufferSource buffers;

    private MeridianSightingRenderer() {
    }

    public static void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        LocalPlayer player = minecraft.player;
        if (level == null || player == null) {
            return;
        }
        boolean holdingStylus = player.getMainHandItem().is(ItemRegistry.COPPER_STYLUS.get())
                || player.getOffhandItem().is(ItemRegistry.COPPER_STYLUS.get());
        if (!holdingStylus && !ClientSight.isActive()) {
            return;
        }
        HitResult hit = minecraft.hitResult;
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos pos = blockHit.getBlockPos();
        if (!(level.getBlockEntity(pos) instanceof OpticNode optic) || !optic.isAimable()) {
            return;
        }

        if (buffers == null) {
            buffers = WorkplaceGeometry.newBufferSource();
        }
        Vec3 camera = minecraft.gameRenderer.getMainCamera().position();
        WorkplaceGeometry geometry = new WorkplaceGeometry(buffers, event.getPoseStack().last(), camera);
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float pulse = WorkplaceGeometry.pulse(level.getGameTime() + partialTick, 0.14, 0.7F);

        OpticAim aim = optic.aim();
        int rgb = (optic.isSlipped() || optic.rayFailure() != null) ? SLIPPED_COLOR : (aim.locked() ? LOCKED_COLOR : SIGHT_COLOR);
        int color = WorkplaceGeometry.argb(rgb, 0.85F * pulse);

        Vec3 start = optic.opticalCenter();
        Vec3 end = start.add(aim.direction().scale(LINE_LENGTH));
        geometry.boxEdges(new AABB(pos).inflate(0.015), color);
        geometry.beam(start, end, WorkplaceGeometry.argb(rgb, 0.75F * pulse));

        buffers.endBatch();
    }
}
