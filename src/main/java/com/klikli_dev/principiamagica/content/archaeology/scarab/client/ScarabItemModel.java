// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scarab.client;

import com.geckolib.model.DefaultedEntityGeoModel;
import com.geckolib.renderer.GeoItemRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabItem;
import net.minecraft.client.Minecraft;
import org.jspecify.annotations.Nullable;

public class ScarabItemModel extends DefaultedEntityGeoModel<SeekingScarabItem> {

    public ScarabItemModel() {
        super(PrincipiaMagica.loc("seeking_scarab"));
    }

    @Override
    public void addAdditionalStateData(SeekingScarabItem animatable, @Nullable Object relatedObject, GeoRenderState renderState) {
        super.addAdditionalStateData(animatable, relatedObject, renderState);
        if (relatedObject instanceof GeoItemRenderer.RenderData renderData) {
            float partialTick = Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false);
            int glowColor = ScarabClientState.computeItemGlowColor(renderData.itemStack(), partialTick);
            renderState.addGeckolibData(ScarabGlowLayer.GLOW_COLOR, glowColor);
        }
    }
}
