// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.magicparticleslib.extrusion.ExtrusionMesh;
import com.klikli_dev.principiamagica.content.libation.AnointingPourOptions;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A live extruded laminar pouring veil for a single Anointing Basin. Spawns refresh its colour, height, and TTL so one
 * smooth veil runs continuously while the basin works, and gently fades out once processing stops.
 */
public final class AnointingPourParticle extends Particle {

    private static final int EXTEND_TICKS = 10;
    private static final int FADE_TICKS = 6;

    private int color;
    private float height;
    private boolean draping;
    private int fadeInAge;

    public AnointingPourParticle(ClientLevel level, double x, double y, double z, AnointingPourOptions options) {
        super(level, x, y, z);
        this.color = options.color();
        this.height = options.height();
        this.draping = options.draping();
        this.lifetime = EXTEND_TICKS;
        this.hasPhysics = false;
        this.updateBounds();
    }

    public void refresh(AnointingPourOptions options) {
        this.color = options.color();
        this.height = options.height();
        this.draping = options.draping();
        this.lifetime = Math.max(this.lifetime, this.age + EXTEND_TICKS);
        this.updateBounds();
    }

    private void updateBounds() {
        this.setBoundingBox(new AABB(
                this.x - 0.5, this.y - this.height - 0.25, this.z - 0.5,
                this.x + 0.5, this.y + 0.25, this.z + 0.5));
    }

    @Override
    public void tick() {
        this.xo = this.x;
        this.yo = this.y;
        this.zo = this.z;
        this.fadeInAge++;
        if (this.age++ >= this.lifetime) {
            this.remove();
        }
    }

    public Vec3 renderOrigin() {
        return new Vec3(this.x, this.y, this.z);
    }

    public ExtrusionMesh buildMesh(float partialTick) {
        float time = this.age + partialTick;
        float fadeIn = Mth.clamp((this.fadeInAge + partialTick) / FADE_TICKS, 0.0F, 1.0F);
        float remaining = this.lifetime - (this.age + partialTick);
        float fadeOut = Mth.clamp(remaining / FADE_TICKS, 0.0F, 1.0F);
        float alpha = Math.min(fadeIn, fadeOut);
        return AnointingPourMeshBuilder.build(this.color, this.height, this.draping, time, alpha);
    }

    @Override
    public ParticleRenderType getGroup() {
        return AnointingPourRenderTypes.GROUP;
    }
}
