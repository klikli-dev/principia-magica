// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.ARGB;
import snownee.jade.api.ui.Element;

/**
 * A bar of the same size and look as the bars of the crosshair HUD, for a Jade tooltip.
 */
public class BarElement extends Element {

    private static final int WIDTH = 60;
    private static final int HEIGHT = 3;
    private static final int TRACK_COLOR = 0xFF303030;

    private final float fraction;
    private final int color;

    public BarElement(float fraction, int color) {
        this.width = WIDTH;
        this.height = HEIGHT;
        this.fraction = Math.clamp(fraction, 0.0F, 1.0F);
        this.color = color;
    }

    @Override
    public Component getNarration() {
        return Component.empty();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int x = this.getX();
        int y = this.getY();
        graphics.fill(x, y, x + WIDTH, y + HEIGHT, TRACK_COLOR);
        graphics.fill(x, y, x + Math.round(WIDTH * this.fraction), y + HEIGHT, ARGB.opaque(this.color));
    }
}
