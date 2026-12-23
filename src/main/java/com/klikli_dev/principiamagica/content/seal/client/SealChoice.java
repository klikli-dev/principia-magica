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
 * A button that shows a choice: an icon at its left, a label next to it, and an optional caption above the label. The icon is an item, or
 * the golem GUI's sprite for a choice that is no item. A selected choice is highlighted. The label is cut to the button's width, and the
 * tooltip shows the full text.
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

    private final IconSource stack;
    private final @Nullable GuiSprite sprite;
    private final @Nullable Component caption;
    private final Component label;
    private final boolean selected;
    private final Runnable onPress;

    /**
     * The icon of a choice: an item, or a sprite when the item is empty.
     */
    @FunctionalInterface
    interface IconSource {
        ItemStack get();
    }

    /**
     * @param x        the left edge
     * @param y        the top edge
     * @param width    the width
     * @param height   the height
     * @param stack    the item the choice shows, or empty for {@code sprite}
     * @param sprite   the sprite the choice shows when the item is empty, or null
     * @param caption  a small line above the label, or null for none
     * @param label    the choice's text
     * @param selected whether the choice is the current one
     * @param onPress  what a click does
     */
    SealChoice(int x, int y, int width, int height, IconSource stack, @Nullable GuiSprite sprite, @Nullable Component caption, Component label,
               boolean selected, Runnable onPress) {
        super(x, y, width, height, label);
        this.stack = stack;
        this.sprite = sprite;
        this.caption = caption;
        this.label = label;
        this.selected = selected;
        this.onPress = onPress;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        boolean hovered = this.active && this.isMouseOver(mouseX, mouseY);
        GuiSprite background = !this.active ? GuiStyles.sprite("button_disabled") : hovered ? GuiStyles.sprite("button_hover") : GuiStyles.sprite("button");
        background.extractRenderState(graphics, this.getX(), this.getY(), this.getWidth(), this.getHeight());
        if (this.selected) {
            graphics.fill(this.getX() + 1, this.getY() + 1, this.getX() + this.getWidth() - 1, this.getY() + this.getHeight() - 1, GuiStyles.ROW_HIGHLIGHT);
        }

        int iconY = this.getY() + (this.getHeight() - ICON) / 2;
        ItemStack shown = this.stack.get();
        if (!shown.isEmpty()) {
            graphics.item(shown, this.getX() + INSET, iconY);
        } else if (this.sprite != null) {
            this.sprite.extractRenderState(graphics, this.getX() + INSET, iconY, ICON, ICON);
        }

        Font font = Minecraft.getInstance().font;
        int textX = this.getX() + INSET + ICON + INSET;
        int textWidth = this.getX() + this.getWidth() - INSET - textX;
        int color = this.active ? GuiStyles.TEXT_PRIMARY : GuiStyles.TEXT_DISABLED;
        if (this.caption == null) {
            String shownLabel = font.plainSubstrByWidth(this.label.getString(), textWidth);
            graphics.text(font, shownLabel, textX, this.getY() + (this.getHeight() - 8) / 2, color, false);
        } else {
            String shownCaption = font.plainSubstrByWidth(this.caption.getString(), textWidth);
            String shownLabel = font.plainSubstrByWidth(this.label.getString(), textWidth);
            graphics.text(font, shownCaption, textX, this.getY() + 3, GuiStyles.TEXT_SECONDARY, false);
            graphics.text(font, shownLabel, textX, this.getY() + this.getHeight() - 3 - 8, color, false);
        }
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (this.active) {
            this.onPress.run();
        }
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
