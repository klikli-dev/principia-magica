// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scarab.client;

import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabEntity;
import net.minecraft.util.Mth;
import org.jspecify.annotations.Nullable;

public class ScarabModel extends DefaultedEntityGeoModel<SeekingScarabEntity> {

    private static final int GLEAM_COLOR = 0xEEC348;

    public ScarabModel() {
        super(PrincipiaMagica.loc("seeking_scarab"));
    }

    @Override
    public void addAdditionalStateData(SeekingScarabEntity animatable, @Nullable Object relatedObject, GeoRenderState renderState) {
        super.addAdditionalStateData(animatable, relatedObject, renderState);
        int tint = animatable.getTarget().tintColor();
        int r = (int) Mth.lerp(0.25F, (GLEAM_COLOR >> 16) & 0xFF, (tint >> 16) & 0xFF);
        int g = (int) Mth.lerp(0.25F, (GLEAM_COLOR >> 8) & 0xFF, (tint >> 8) & 0xFF);
        int b = (int) Mth.lerp(0.25F, GLEAM_COLOR & 0xFF, tint & 0xFF);
        renderState.addGeckolibData(ScarabGlowLayer.GLOW_COLOR, 0xFF000000 | (r << 16) | (g << 8) | b);
    }
}
