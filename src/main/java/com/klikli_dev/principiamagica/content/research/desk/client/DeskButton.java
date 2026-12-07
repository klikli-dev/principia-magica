// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk.client;

import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.api.widget.WidgetDefaults;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout.Rect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.jspecify.annotations.Nullable;

/**
 * A button of the Scribe's Desk: a sprite that changes on hover and when disabled, with an optional text drawn centred over it, such as an
 * arrow. It plays the shared click sound, see {@link WidgetDefaults#playClickSound()}.
 */
final class DeskButton extends AbstractWidget {

    private final GuiSprite sprite;
    private final GuiSprite hoverSprite;
    private final GuiSprite disabledSprite;
    private final @Nullable String label;
    private final Runnable onPress;

    /**
     * @param rect           the button's rectangle, in screen pixels
     * @param sprite         the sprite of the button
     * @param hoverSprite    the sprite while the mouse is over the button
     * @param disabledSprite the sprite while the button is inactive
     * @param label          the text drawn over the sprite, or null
     * @param onPress        runs on a left click, while the button is active
     */
    DeskButton(Rect rect, GuiSprite sprite, GuiSprite hoverSprite, GuiSprite disabledSprite, @Nullable String label, Runnable onPress) {
        super(rect.x(), rect.y(), rect.width(), rect.height(), Component.empty());
        this.sprite = sprite;
        this.hoverSprite = hoverSprite;
        this.disabledSprite = disabledSprite;
        this.label = label;
        this.onPress = onPress;
    }

    /**
     * @param tooltip the tooltip shown while the mouse rests on the button
     */
    DeskButton withTooltip(Component tooltip) {
        this.setTooltip(Tooltip.create(tooltip));
        return this;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        GuiSprite background = !this.isActive() ? this.disabledSprite : this.isHovered() ? this.hoverSprite : this.sprite;
        background.extractRenderState(graphics, this.getX(), this.getY(), this.getWidth(), this.getHeight());

        if (this.label != null) {
            Font font = Minecraft.getInstance().font;
            int x = this.getX() + (this.getWidth() - font.width(this.label)) / 2;
            int y = this.getY() + (this.getHeight() - LabelWidget.GLYPH_HEIGHT) / 2;
            graphics.text(font, this.label, x, y, this.isActive() ? GuiStyles.TEXT_PRIMARY : GuiStyles.TEXT_DISABLED, false);
        }
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        WidgetDefaults.playClickSound();
        this.onPress.run();
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
