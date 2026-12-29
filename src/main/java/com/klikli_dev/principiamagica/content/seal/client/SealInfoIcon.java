// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * The info icon of the Scribe's Desk as a mark that only explains: its tooltip is the text, and a click does nothing.
 */
public final class SealInfoIcon extends AbstractWidget {

    private static final GuiSprite ICON = sprite("info_button");
    private static final GuiSprite ICON_HOVER = sprite("info_button_hover");

    public SealInfoIcon(int x, int y, int width, int height, Component text) {
        super(x, y, width, height, text);
        this.setTooltip(Tooltip.create(text));
    }

    private static GuiSprite sprite(String name) {
        return new GuiSprite(PrincipiaMagica.loc("scribes_desk/" + name), SealLayout.INFO_SIZE, SealLayout.INFO_SIZE);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        (this.isHovered() ? ICON_HOVER : ICON).extractRenderState(graphics, this.getX(), this.getY());
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        return false;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }
}
