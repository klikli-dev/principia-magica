// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.client;

import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.base.GeoRenderState;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.golem.entity.CourierDouble;
import com.klikli_dev.principiamagica.registry.GolemMaterialRegistry;
import net.minecraft.resources.Identifier;
import org.jspecify.annotations.Nullable;

/**
 * The golem's model for the courier's double: the same model and the same material texture as the golem, see {@link GolemModel}.
 */
public class CourierDoubleModel extends DefaultedEntityGeoModel<CourierDouble> {

    public CourierDoubleModel() {
        super(PrincipiaMagica.loc("golem"));
    }

    @Override
    public void addAdditionalStateData(CourierDouble animatable, @Nullable Object relatedObject, GeoRenderState renderState) {
        super.addAdditionalStateData(animatable, relatedObject, renderState);

        renderState.addGeckolibData(GolemModel.TEXTURE, animatable.getSpec().material().value().texture());
    }

    @Override
    public Identifier getTextureResource(GeoRenderState renderState) {
        return renderState.getOrDefaultGeckolibData(GolemModel.TEXTURE, GolemMaterialRegistry.WOOD.value().texture());
    }
}
