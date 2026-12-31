// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.magicparticleslib.extrusion.ExtrusionMesh;
import com.klikli_dev.magicparticleslib.extrusion.ExtrusionQuad;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.state.level.ParticleGroupRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * Batches all visible {@link AnointingPourParticle} extruded veils in a single render pass.
 */
public record AnointingPourRenderState(List<Entry> entries) implements ParticleGroupRenderState {
    public AnointingPourRenderState {
        entries = List.copyOf(entries);
    }

    @Override
    public void submit(SubmitNodeCollector submitNodeCollector, CameraRenderState camera) {
        if (this.entries.isEmpty()) {
            return;
        }
        for (Entry entry : this.entries) {
            PoseStack poseStack = new PoseStack();
            Vec3 origin = entry.origin();
            poseStack.translate(origin.x - camera.pos.x(), origin.y - camera.pos.y(), origin.z - camera.pos.z());
            submitNodeCollector.submitCustomGeometry(
                    poseStack,
                    AnointingPourRenderTypes.renderType(),
                    (pose, consumer) -> {
                        for (ExtrusionQuad quad : entry.mesh().quads()) {
                            quad.first().emit(consumer, pose, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                            quad.second().emit(consumer, pose, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                            quad.third().emit(consumer, pose, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                            quad.fourth().emit(consumer, pose, LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
                        }
                    }
            );
        }
    }

    public record Entry(ExtrusionMesh mesh, Vec3 origin) {
    }
}
