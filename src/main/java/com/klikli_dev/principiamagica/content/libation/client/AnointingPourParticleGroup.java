// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.magicparticleslib.extrusion.ExtrusionMesh;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.particle.ParticleGroup;
import net.minecraft.client.renderer.culling.Frustum;

import java.util.ArrayList;

public final class AnointingPourParticleGroup extends ParticleGroup<AnointingPourParticle> {
    public AnointingPourParticleGroup(ParticleEngine engine) {
        super(engine);
    }

    @Override
    public AnointingPourRenderState extractRenderState(Frustum frustum, Camera camera, float partialTickTime) {
        ArrayList<AnointingPourRenderState.Entry> entries = new ArrayList<>(this.particles.size());
        for (AnointingPourParticle particle : this.particles) {
            if (!frustum.isVisible(particle.getBoundingBox())) {
                continue;
            }
            ExtrusionMesh mesh = particle.buildMesh(partialTickTime);
            if (!mesh.isEmpty()) {
                entries.add(new AnointingPourRenderState.Entry(mesh, particle.renderOrigin()));
            }
        }
        return new AnointingPourRenderState(entries);
    }
}
