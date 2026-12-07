// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scarab.client;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.constant.DataTickets;
import com.geckolib.constant.dataticket.DataTicket;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.GeoRenderer;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.util.LightCoordsUtil;

/**
 * Emissive glowmask layer for the Seeking Scarab that tints and dims/brightens the inlaid Gleam veins
 * using {@link #GLOW_COLOR}. Skips rendering when {@code GLOW_COLOR == 0}.
 */
public class ScarabGlowLayer<T extends GeoAnimatable, O, R extends GeoRenderState> extends AutoGlowingGeoLayer<T, O, R> {

    public static final DataTicket<Integer> GLOW_COLOR = DataTicket.create("scarab_glow_color", Integer.class);

    public ScarabGlowLayer(GeoRenderer<T, O, R> renderer) {
        super(renderer);
    }

    /**
     * Always full sky light, so the Gleam veins stay bright underwater and in caves. The glowmask is not lit by the world.
     */
    @Override
    protected int getBrightness(R renderState) {
        return LightCoordsUtil.FULL_SKY;
    }

    @Override
    public void submitRenderTask(RenderPassInfo<R> renderPassInfo, SubmitNodeCollector renderTasks) {
        Integer glowColor = renderPassInfo.renderState().getGeckolibData(GLOW_COLOR);
        if (glowColor == null || glowColor == 0) {
            return;
        }
        int previousColor = renderPassInfo.renderState().getOrDefaultGeckolibData(DataTickets.RENDER_COLOR, -1);
        renderPassInfo.renderState().addGeckolibData(DataTickets.RENDER_COLOR, glowColor);
        super.submitRenderTask(renderPassInfo, renderTasks);
        renderPassInfo.renderState().addGeckolibData(DataTickets.RENDER_COLOR, previousColor);
    }
}
