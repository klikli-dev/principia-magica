// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scarab.client;

import com.geckolib.renderer.GeoItemRenderer;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.RenderPassInfo;
import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabItem;

public class ScarabItemRenderer extends GeoItemRenderer<SeekingScarabItem> {

    public ScarabItemRenderer() {
        super(new ScarabItemModel());
        this.withRenderLayer(new ScarabGlowLayer<>(this));
    }

    @Override
    public void adjustRenderPose(RenderPassInfo<GeoRenderState> renderPassInfo) {
        renderPassInfo.poseStack().translate(0.5F, 0.35F, 0.5F);
    }
}
