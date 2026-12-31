// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.client;

import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceGeometry;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticAim;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticalTrace;
import com.klikli_dev.principiamagica.content.sight.ClientSight;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import com.klikli_dev.principiamagica.registry.ItemRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jspecify.annotations.Nullable;

/**
 * When the player holds the Copper Stylus (or has active Sight) and looks at any aimable {@link OpticNode},
 * draws a sighting line showing the exact exit path and a soft frame on the optic block. When a source optic
 * is selected on the Stylus for auto-aiming, highlights the source and previews the auto-aim line toward any
 * hovered target optic or Dais.
 */
public final class MeridianSightingRenderer {

    private static final int SIGHT_COLOR = 0xA08347;
    private static final int LOCKED_COLOR = 0x59A69A;
    private static final int SLIPPED_COLOR = 0xE05A3A;
    private static final int ALIGNED_COLOR = 0x55DD88;
    private static final int SELECTED_COLOR = 0xE5C158;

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
        ItemStack stylus = heldStylus(player);
        boolean holdingStylus = stylus != null;
        if (!holdingStylus && !ClientSight.isActive()) {
            return;
        }

        BlockPos selectedPos = null;
        OpticNode selectedOptic = null;
        if (stylus != null) {
            GlobalPos pending = stylus.get(DataComponentRegistry.STYLUS_OPTIC.get());
            if (pending != null && pending.dimension().equals(level.dimension())
                    && level.getBlockEntity(pending.pos()) instanceof OpticNode node && node.isAimable()) {
                selectedPos = pending.pos();
                selectedOptic = node;
            }
        }

        BlockPos hoveredPos = null;
        OpticNode hoveredOptic = null;
        HitResult hit = minecraft.hitResult;
        if (hit instanceof BlockHitResult blockHit && hit.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = blockHit.getBlockPos();
            if (level.getBlockEntity(pos) instanceof OpticNode node) {
                hoveredPos = pos;
                hoveredOptic = node;
            }
        }

        if (selectedOptic == null && (hoveredOptic == null || !hoveredOptic.isAimable())) {
            return;
        }

        if (buffers == null) {
            buffers = WorkplaceGeometry.newBufferSource();
        }
        Vec3 camera = minecraft.gameRenderer.getMainCamera().position();
        WorkplaceGeometry geometry = new WorkplaceGeometry(buffers, event.getPoseStack().last(), camera);
        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float pulse = WorkplaceGeometry.pulse(level.getGameTime() + partialTick, 0.14, 0.7F);

        if (selectedOptic != null && selectedPos != null) {
            geometry.boxEdges(new AABB(selectedPos).inflate(0.02), WorkplaceGeometry.argb(SELECTED_COLOR, 0.9F * pulse));
            if (hoveredOptic != null && hoveredPos != null && !hoveredPos.equals(selectedPos)) {
                OpticAim previewAim = OpticAim.aimAt(selectedOptic.opticalCenter(), hoveredOptic.opticalCenter(), false);
                OpticalTrace.Alignment alignment = OpticalTrace.checkAlignment(
                        selectedOptic.opticalCenter(), previewAim.direction(), hoveredOptic.opticalCenter());
                OpticalTrace.PreviewHit preview = OpticalTrace.preview(level, selectedPos, previewAim);
                int rgb = alignment == OpticalTrace.Alignment.ALIGNED ? ALIGNED_COLOR : SLIPPED_COLOR;
                geometry.beam(preview.from(), preview.to(), WorkplaceGeometry.argb(rgb, 0.85F * pulse));
                geometry.boxEdges(new AABB(hoveredPos).inflate(0.02), WorkplaceGeometry.argb(rgb, 0.85F * pulse));
            } else {
                renderOpticSighting(level, geometry, selectedPos, selectedOptic, pulse);
            }
        } else if (hoveredOptic != null && hoveredPos != null && hoveredOptic.isAimable()) {
            renderOpticSighting(level, geometry, hoveredPos, hoveredOptic, pulse);
        }

        buffers.endBatch();
    }

    private static void renderOpticSighting(ClientLevel level, WorkplaceGeometry geometry, BlockPos pos, OpticNode optic, float pulse) {
        OpticAim aim = optic.aim();
        int rgb = (optic.isSlipped() || optic.rayFailure() != null) ? SLIPPED_COLOR : (aim.locked() ? LOCKED_COLOR : SIGHT_COLOR);
        int color = WorkplaceGeometry.argb(rgb, 0.85F * pulse);

        OpticalTrace.PreviewHit preview = OpticalTrace.preview(level, pos, aim);
        geometry.boxEdges(new AABB(pos).inflate(0.015), color);
        geometry.beam(preview.from(), preview.to(), WorkplaceGeometry.argb(rgb, 0.75F * pulse));
        if (preview.hitNode() != null) {
            geometry.boxEdges(new AABB(preview.hitNode()).inflate(0.015), WorkplaceGeometry.argb(ALIGNED_COLOR, 0.65F * pulse));
        }
    }

    private static @Nullable ItemStack heldStylus(LocalPlayer player) {
        if (player.getMainHandItem().is(ItemRegistry.COPPER_STYLUS.get())) {
            return player.getMainHandItem();
        }
        if (player.getOffhandItem().is(ItemRegistry.COPPER_STYLUS.get())) {
            return player.getOffhandItem();
        }
        return null;
    }
}
