// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.client;

import com.geckolib.renderer.GeoEntityRenderer;
import com.klikli_dev.principiamagica.content.golem.entity.CourierDouble;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import org.jspecify.annotations.Nullable;

/**
 * Draws the courier's double as the golem it stands for, see {@link CourierDouble}.
 */
public class CourierDoubleRenderer extends GeoEntityRenderer<CourierDouble, GolemRenderState> {

    public CourierDoubleRenderer(EntityRendererProvider.Context context) {
        super(context, new CourierDoubleModel());

        // The back item, the tool in the hand, and the item handed over, as the golem's own; see CourierItemLayer
        this.withRenderLayer(new CourierItemLayer(context, this));
    }

    @Override
    public GolemRenderState createRenderState(CourierDouble animatable, @Nullable Void relatedObject) {
        return new GolemRenderState();
    }
}
