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
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * A button with an icon at its left and a label next to it: the item the choice shows, or the golem GUI's sprite when the item is empty. The
 * label is cut to the button's width, and the tooltip shows the full text.
 */
final class SealChoice extends AbstractWidget {

    /**
     * The side of the icon.
     */
    static final int ICON = 16;
    /**
     * The inset of the icon from the button's edges.
     */
    static final int INSET = 4;

    private final ItemStack shown;
    private final @Nullable GuiSprite sprite;
    private final Component label;
    private final Runnable onPress;

    /**
     * @param x       the left edge
     * @param y       the top edge
     * @param width   the width
     * @param height  the height
     * @param shown   the item the button shows, or empty for {@code sprite}
     * @param sprite  the sprite the button shows when the item is empty, or null
     * @param label   the button's text
     * @param onPress what a click does
     */
    SealChoice(int x, int y, int width, int height, ItemStack shown, @Nullable GuiSprite sprite, Component label, Runnable onPress) {
        super(x, y, width, height, label);
        this.shown = shown;
        this.sprite = sprite;
        this.label = label;
        this.onPress = onPress;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        boolean hovered = this.isMouseOver(mouseX, mouseY);
        GuiSprite background = hovered ? GuiStyles.sprite("button_hover") : GuiStyles.sprite("button");
        background.extractRenderState(graphics, this.getX(), this.getY(), this.getWidth(), this.getHeight());

        int iconY = this.getY() + (this.getHeight() - ICON) / 2;
        if (!this.shown.isEmpty()) {
            graphics.item(this.shown, this.getX() + INSET, iconY);
        } else if (this.sprite != null) {
            this.sprite.extractRenderState(graphics, this.getX() + INSET, iconY, ICON, ICON);
        }

        Font font = Minecraft.getInstance().font;
        int textX = this.getX() + INSET + ICON + INSET;
        int textWidth = this.getX() + this.getWidth() - INSET - textX;
        String shownLabel = font.plainSubstrByWidth(this.label.getString(), textWidth);
        graphics.text(font, shownLabel, textX, this.getY() + (this.getHeight() - 8) / 2, GuiStyles.TEXT_PRIMARY, false);
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        this.onPress.run();
    }

    /**
     * The tooltip is set by the page, so the full text is always there for a button whose label is cut.
     */
    void explain(Component tooltip) {
        this.setTooltip(Tooltip.create(tooltip));
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, this.label);
    }
}
