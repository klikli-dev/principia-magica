// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.PrincipiaMagica;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/**
 * Render type, particle group key and texture for {@link AnointingPourParticle}.
 */
public final class AnointingPourRenderTypes {

    public static final ParticleRenderType GROUP = new ParticleRenderType("principiamagica:anointing_pour");

    private static final Identifier TEXTURE = PrincipiaMagica.loc("textures/particle/anointing_pour.png");

    private AnointingPourRenderTypes() {
    }

    /**
     * @return the vanilla translucent emissive entity render type with the pour texture. Its vertex format is {@code ENTITY} in QUADS mode,
     * matching the quads emitted by {@link AnointingPourRenderState}.
     */
    public static RenderType renderType() {
        return RenderTypes.entityTranslucentEmissive(TEXTURE);
    }
}
