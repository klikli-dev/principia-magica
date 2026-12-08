// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.content.sight.SightEffect;
import com.klikli_dev.principiamagica.content.sight.SightSparkleOptions;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.renderer.state.level.QuadParticleRenderState;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

/**
 * A soft sparkle on the face of a suspicious block, see {@link SightSparkleOptions}. It fades in and out with a triangle over its life, and its size
 * swells and settles with the same curve. It drifts up very slowly, and it is full bright, so it reads as a gleam in the dark too.
 * <p>
 * The alpha and the size are set when the particle is extracted, not when it ticks, so they move smoothly between ticks.
 */
public class SightSparkleParticle extends SingleQuadParticle {

    /**
     * How long a sparkle lives, in ticks.
     */
    private static final int LIFETIME_TICKS = 30;

    /**
     * The size of a sparkle in blocks, at the middle of its life. The size swells to 1.2 times this and settles to 0.8 times it.
     */
    private static final float BASE_SIZE = 0.07F;

    /**
     * The alpha of a sparkle at the middle of its life.
     */
    private static final float PEAK_ALPHA = 0.85F;

    /**
     * The upward drift in blocks per tick, which is slowed by the friction, so a sparkle rises a fraction of a block.
     */
    private static final double RISE_PER_TICK = 0.006D;

    /**
     * A pale tint of the Sight blue, see {@link SightEffect}.
     */
    private static final float TINT_RED = 0.78F;
    private static final float TINT_GREEN = 0.88F;
    private static final float TINT_BLUE = 1.0F;

    private SightSparkleParticle(ClientLevel level, double x, double y, double z, TextureAtlasSprite sprite) {
        super(level, x, y, z, sprite);
        this.lifetime = LIFETIME_TICKS;
        this.hasPhysics = false;
        this.friction = 0.96F;
        this.quadSize = BASE_SIZE;
        this.setParticleSpeed(0.0D, RISE_PER_TICK, 0.0D);
        this.setColor(TINT_RED, TINT_GREEN, TINT_BLUE);
    }

    @Override
    public SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }

    @Override
    public int getLightCoords(float partialTick) {
        return LightCoordsUtil.FULL_BRIGHT;
    }

    @Override
    public void extract(QuadParticleRenderState renderState, Camera camera, float partialTickTime) {
        float t = Mth.clamp((this.age + partialTickTime) / this.lifetime, 0.0F, 1.0F);
        float triangle = 1.0F - Math.abs(2.0F * t - 1.0F);
        float swell = (float) Math.sin(Math.PI * t);
        this.setAlpha(PEAK_ALPHA * triangle);
        this.quadSize = BASE_SIZE * (0.8F + 0.4F * swell);
        super.extract(renderState, camera, partialTickTime);
    }

    /**
     * Provides the sparkles with one of the sprites of the sprite set, picked at random.
     */
    public static class Provider implements ParticleProvider<SightSparkleOptions> {
        private final SpriteSet sprites;

        public Provider(SpriteSet sprites) {
            this.sprites = sprites;
        }

        @Override
        public Particle createParticle(SightSparkleOptions options, ClientLevel level, double x, double y, double z, double xAux, double yAux, double zAux, RandomSource random) {
            return new SightSparkleParticle(level, x, y, z, this.sprites.get(random));
        }
    }
}
