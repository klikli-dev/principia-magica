// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * A text button in the golem GUI's look: the golem's button sprite with its label centred. The label is cut to the button's width, and the
 * button's tooltip shows the full text, so a cut label can always be read. A button that is not active draws its disabled sprite and takes no
 * clicks.
 */
public final class SealTextButton extends AbstractWidget {

    /**
     * The label of a disabled button: darker than the golem's disabled text, which is too light on the grey disabled sprite.
     */
    private static final int DISABLED_TEXT = 0xFF5C4336;

    private final Component label;
    private final Runnable onPress;

    public SealTextButton(int x, int y, int width, int height, Component label, Runnable onPress) {
        super(x, y, width, height, label);
        this.label = label;
        this.onPress = onPress;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        boolean hovered = this.active && mouseX >= this.getX() && mouseX < this.getX() + this.getWidth()
                && mouseY >= this.getY() && mouseY < this.getY() + this.getHeight();
        GuiSprite sprite = !this.active ? GuiStyles.sprite("button_disabled") : hovered ? GuiStyles.sprite("button_hover") : GuiStyles.sprite("button");
        sprite.extractRenderState(graphics, this.getX(), this.getY(), this.getWidth(), this.getHeight());

        Font font = Minecraft.getInstance().font;
        String shown = font.plainSubstrByWidth(this.label.getString(), this.getWidth() - 4);
        int color = this.active ? GuiStyles.TEXT_PRIMARY : DISABLED_TEXT;
        graphics.text(font, shown, this.getX() + (this.getWidth() - font.width(shown)) / 2, this.getY() + (this.getHeight() - 8) / 2, color, false);
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (this.active) {
            this.onPress.run();
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, this.label);
    }
}
