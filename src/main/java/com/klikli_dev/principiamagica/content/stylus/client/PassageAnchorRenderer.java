// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceGeometry;
import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceRenderTypes;
import com.klikli_dev.principiamagica.content.stylus.item.CastingStylusData;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorAim;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorColor;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorData;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchorIcon;
import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchors;
import com.klikli_dev.principiamagica.content.stylus.world.PassageTeleport;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import org.jspecify.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.SequencedMap;

/**
 * In-world x-ray Travel Anchor markers while Anchor Step is active or the player stands on an anchor: gentle gold
 * pulsing billboards with the anchor's icon on anchors in direct-aim range, and a brighter, larger highlighted marker
 * with name and distance for the aimed anchor.
 */
public final class PassageAnchorRenderer {

    private static final float FADE_SECONDS = 0.16F;
    private static final int ICON_BUFFER_SIZE = 256;

    private static float fade;
    private static long lastNanos;
    private static MultiBufferSource.@Nullable BufferSource buffers;
    private static MultiBufferSource.@Nullable BufferSource iconBuffers;
    private static final ByteBufferBuilder LABEL_BUFFER = new ByteBufferBuilder(512);

    private PassageAnchorRenderer() {
    }

    public static void reset() {
        fade = 0.0F;
        lastNanos = 0L;
        buffers = null;
        iconBuffers = null;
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

    private static MultiBufferSource.BufferSource newIconBufferSource() {
        SequencedMap<RenderType, ByteBufferBuilder> fixed = new LinkedHashMap<>();
        for (PassageAnchorIcon icon : PassageAnchorIcon.values()) {
            fixed.put(WorkplaceRenderTypes.travelAnchorIconXray(icon), new ByteBufferBuilder(ICON_BUFFER_SIZE));
        }
        return MultiBufferSource.immediateWithBuffers(fixed, new ByteBufferBuilder(ICON_BUFFER_SIZE));
    }

    public static void onRenderLevelStage(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null) {
            fade = 0.0F;
            lastNanos = 0L;
            return;
        }
        long now = System.nanoTime();
        float dt = lastNanos == 0L ? 0.0F : Math.clamp((now - lastNanos) / 1_000_000_000.0F, 0.0F, 0.1F);
        lastNanos = now;

        boolean active = PassageAnchors.hasSolarPassage(player) || PassageAnchors.isStandingOnAnchor(level, player);
        float target = active ? 1.0F : 0.0F;
        float step = dt / FADE_SECONDS;
        if (target > fade) {
            fade = Math.min(target, fade + step);
        } else if (target < fade) {
            fade = Math.max(target, fade - step);
        }
        if (fade <= 0.001F || ClientPassageAnchors.all().isEmpty()) {
            return;
        }

        float partialTick = minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false);
        float time = level.getGameTime() + partialTick;
        float pulse = WorkplaceGeometry.pulse(time, 0.08, 0.7F);
        Vec3 camera = minecraft.gameRenderer.getMainCamera().position();
        Vec3 eye = player.getEyePosition(partialTick);
        Vec3 look = player.getViewVector(partialTick);
        ItemStack stylus = CastingStylusData.heldStylus(player);
        double directRange = PassageAnchors.hasSolarPassage(player) && stylus != null
                ? PassageTeleport.directRange(CastingStylusData.collet(stylus))
                : PassageTeleport.STANDALONE_DIRECT_RANGE;
        BlockPos exclude = PassageAnchors.standingAnchorPos(level, player);
        Map<BlockPos, PassageAnchorData.AnchorEntry> anchors = ClientPassageAnchors.all();
        BlockPos aimed = PassageAnchorAim.pick(eye, look, anchors.keySet(), directRange, exclude);

        if (buffers == null) {
            buffers = WorkplaceGeometry.newBufferSource();
        }
        if (iconBuffers == null) {
            iconBuffers = newIconBufferSource();
        }
        PoseStack poseStack = event.getPoseStack();
        PoseStack.Pose pose = poseStack.last();
        WorkplaceGeometry geometry = new WorkplaceGeometry(buffers, pose, camera);

        double playerX = player.getX();
        double playerY = player.getY();
        double playerZ = player.getZ();
        double directRangeSqr = directRange * directRange;
        for (Map.Entry<BlockPos, PassageAnchorData.AnchorEntry> entry : anchors.entrySet()) {
            BlockPos pos = entry.getKey();
            if (pos.equals(exclude)) {
                continue;
            }
            double dx = pos.getX() + 0.5 - playerX;
            double dy = pos.getY() + 0.5 - playerY;
            double dz = pos.getZ() + 0.5 - playerZ;
            if (dx * dx + dy * dy + dz * dz > directRangeSqr && !pos.equals(aimed)) {
                continue;
            }
            Vec3 marker = markerPos(pos, time);
            double distance = camera.distanceTo(marker);
            boolean isAimed = pos.equals(aimed);
            float size = markerSize(distance, isAimed ? 1.35F : 1.0F);
            int entryColor = entry.getValue().color();
            boolean dark = PassageAnchorColor.isDark(entryColor);
            int color = PassageAnchorColor.worldMarkerColor(entryColor, isAimed);
            float alpha = fade * pulse * (isAimed ? 1.0F : 0.62F);
            int argb = WorkplaceGeometry.argb(color, alpha);
            if (dark) {
                int outlineArgb = WorkplaceGeometry.argb(PassageAnchorColor.WORLD_OUTLINE_RGB, alpha);
                geometry.travelAnchorGlyph(marker, size * 1.35F, outlineArgb);
            }
            geometry.travelAnchorGlyph(marker, size, argb);

            PassageAnchorIcon icon = PassageAnchorIcon.fromId(entry.getValue().icon());
            float iconSize = size * 0.75F;
            Vec3 iconPos = marker.add(0.0, size * 0.68, 0.0);
            float iconAlpha = fade * pulse * (isAimed ? 1.0F : 0.75F);
            int iconArgb = WorkplaceGeometry.argb(color, iconAlpha);
            if (dark) {
                int outlineArgb = WorkplaceGeometry.argb(PassageAnchorColor.WORLD_OUTLINE_RGB, iconAlpha);
                drawBillboard(iconBuffers.getBuffer(WorkplaceRenderTypes.travelAnchorIconXray(icon)),
                        pose, camera, iconPos, iconSize * 1.3F, outlineArgb);
            }
            drawBillboard(iconBuffers.getBuffer(WorkplaceRenderTypes.travelAnchorIconXray(icon)),
                    pose, camera, iconPos, iconSize, iconArgb);
        }

        buffers.endBatch();
        iconBuffers.endBatch();

        if (aimed != null) {
            Component name = PassageAnchors.displayName(aimed, ClientPassageAnchors.name(aimed));
            long distanceMeters = Math.round(player.position().distanceTo(PassageAnchors.center(aimed)));
            Component label = Component.translatable("hud.principiamagica.passage.aimed_label", name, distanceMeters);
            Vec3 aimedMarker = markerPos(aimed, time);
            double aimedDistance = camera.distanceTo(aimedMarker);
            float aimedSize = markerSize(aimedDistance, 1.35F);
            Vec3 labelPos = aimedMarker.add(0.0, aimedSize * 0.68 + aimedSize * 0.65, 0.0);
            int anchorColor = ClientPassageAnchors.color(aimed);
            int labelColor = PassageAnchorColor.isDark(anchorColor)
                    ? PassageAnchorColor.WORLD_OUTLINE_RGB
                    : PassageAnchorColor.highlightColor(anchorColor);
            drawLabel(minecraft, poseStack, camera, labelPos, label,
                    WorkplaceGeometry.argb(labelColor, fade * (0.7F + 0.3F * pulse)));
        }
    }

    private static Vec3 markerPos(BlockPos pos, float time) {
        double bob = Math.sin((time + pos.hashCode()) * 0.06) * 0.035;
        return new Vec3(pos.getX() + 0.5, pos.getY() + 0.95 + bob, pos.getZ() + 0.5);
    }

    private static float markerSize(double distance, float scale) {
        return Math.clamp((float) distance * 0.042F, 0.38F, 3.0F) * scale;
    }

    private static void drawBillboard(VertexConsumer consumer, PoseStack.Pose pose, Vec3 camera,
                                      Vec3 centre, float size, int argb) {
        Vec3 toCamera = camera.subtract(centre);
        if (toCamera.lengthSqr() < 1.0E-10) {
            return;
        }
        Vec3 toCameraUnit = toCamera.normalize();
        Vec3 right = new Vec3(0.0, 1.0, 0.0).cross(toCameraUnit);
        if (right.lengthSqr() < 1.0E-10) {
            right = new Vec3(1.0, 0.0, 0.0);
        }
        right = right.normalize().scale(size * 0.5);
        Vec3 up = toCameraUnit.cross(right).normalize().scale(size * 0.5);
        vertex(consumer, pose, camera, centre.subtract(right).add(up), 0.0F, 0.0F, argb);
        vertex(consumer, pose, camera, centre.add(right).add(up), 1.0F, 0.0F, argb);
        vertex(consumer, pose, camera, centre.add(right).subtract(up), 1.0F, 1.0F, argb);
        vertex(consumer, pose, camera, centre.subtract(right).subtract(up), 0.0F, 1.0F, argb);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, Vec3 camera,
                               Vec3 position, float u, float v, int argb) {
        consumer.addVertex(pose,
                        (float) (position.x - camera.x),
                        (float) (position.y - camera.y),
                        (float) (position.z - camera.z))
                .setUv(u, v)
                .setColor(argb);
    }

    private static void drawLabel(Minecraft minecraft, PoseStack poseStack, Vec3 camera, Vec3 worldPos,
                                  Component text, int color) {
        float scale = 0.022F;
        MultiBufferSource.BufferSource textBuffers = MultiBufferSource.immediate(LABEL_BUFFER);
        poseStack.pushPose();
        poseStack.translate(worldPos.x - camera.x, worldPos.y - camera.y, worldPos.z - camera.z);
        poseStack.mulPose(minecraft.gameRenderer.getMainCamera().rotation());
        poseStack.scale(scale, -scale, scale);
        float x = -minecraft.font.width(text) / 2.0F;
        minecraft.font.drawInBatch(text, x, 0.0F, color, true, poseStack.last().pose(), textBuffers,
                Font.DisplayMode.SEE_THROUGH, 0, 0xF000F0);
        poseStack.popPose();
        textBuffers.endBatch();
    }
}
