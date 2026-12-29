// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.gui;

import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarratedElementType;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * A slider for two equal states: left icon (16x16), gap (2), slider (26x12 centred vertically), gap (2), right icon (16x16), 62x16 in all.
 * <p>
 * The chosen side's icon is drawn at full opacity; the other side's icon is drawn at 40% opacity. When disabled, no hover sprite is drawn and both
 * icons are drawn at 40% opacity. Clicking an icon chooses that state; clicking the slider switches to the other state. Keyboard Space/Enter also
 * toggles.
 */
public final class ChoiceSwitch extends AbstractWidget {

    public static final int ICON_SIZE = 16;
    public static final int GAP = 2;
    public static final int SLIDER_WIDTH = 26;
    public static final int SLIDER_HEIGHT = 12;
    public static final int WIDTH = ICON_SIZE + GAP + SLIDER_WIDTH + GAP + ICON_SIZE;
    public static final int HEIGHT = ICON_SIZE;

    public static final int LEFT_ICON_X = 0;
    public static final int SLIDER_X = ICON_SIZE + GAP;
    public static final int SLIDER_Y = (HEIGHT - SLIDER_HEIGHT) / 2;
    public static final int RIGHT_ICON_X = SLIDER_X + SLIDER_WIDTH + GAP;

    private static final float DIM_ALPHA = 0.4F;

    private final GuiSprite leftIcon;
    private final GuiSprite rightIcon;
    private final boolean rightSelected;
    private final Consumer<Boolean> onChange;
    private final Component narration;

    /**
     * @param x             the left edge
     * @param y             the top edge
     * @param leftIcon      the icon for the left state ({@code false})
     * @param rightIcon     the icon for the right state ({@code true})
     * @param rightSelected whether the right state ({@code true}) is currently chosen
     * @param active        whether the switch can be changed
     * @param narration     the narration title
     * @param tooltip       the tooltip shown on hover (state sentence + click action, or disabled reason)
     * @param onChange      called with the new state ({@code false} = left, {@code true} = right) when changed
     */
    public ChoiceSwitch(int x, int y, GuiSprite leftIcon, GuiSprite rightIcon, boolean rightSelected, boolean active,
                        Component narration, Component tooltip, Consumer<Boolean> onChange) {
        super(x, y, WIDTH, HEIGHT, narration);
        this.leftIcon = leftIcon;
        this.rightIcon = rightIcon;
        this.rightSelected = rightSelected;
        this.active = active;
        this.narration = narration;
        this.onChange = onChange;
        this.setTooltip(Tooltip.create(tooltip));
    }

    /**
     * Computes which state a click at {@code relativeX} (0..{@link #WIDTH}-1) selects.
     * Clicking the left icon selects {@code false}; clicking the right icon selects {@code true}; clicking the slider (or gap) toggles.
     *
     * @param current   the current state ({@code false} = left, {@code true} = right)
     * @param relativeX the click x relative to the widget's left edge
     * @return the next state
     */
    public static boolean nextState(boolean current, double relativeX) {
        if (relativeX < ICON_SIZE) {
            return false;
        }
        if (relativeX >= RIGHT_ICON_X) {
            return true;
        }
        return !current;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        boolean hovered = this.active && this.isMouseOver(mouseX, mouseY);
        String sliderName = this.rightSelected
                ? (hovered ? "switch_right_hover" : "switch_right")
                : (hovered ? "switch_left_hover" : "switch_left");
        GuiSprite slider = GuiStyles.sprite(sliderName);
        slider.extractRenderState(graphics, this.getX() + SLIDER_X, this.getY() + SLIDER_Y, SLIDER_WIDTH, SLIDER_HEIGHT);

        float leftAlpha = this.active && !this.rightSelected ? 1.0F : DIM_ALPHA;
        float rightAlpha = this.active && this.rightSelected ? 1.0F : DIM_ALPHA;

        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, this.leftIcon.sprite(),
                this.getX() + LEFT_ICON_X, this.getY(), ICON_SIZE, ICON_SIZE, leftAlpha);
        graphics.blitSprite(RenderPipelines.GUI_TEXTURED, this.rightIcon.sprite(),
                this.getX() + RIGHT_ICON_X, this.getY(), ICON_SIZE, ICON_SIZE, rightAlpha);
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (!this.active) {
            return;
        }
        boolean next = nextState(this.rightSelected, event.x() - this.getX());
        if (next != this.rightSelected) {
            this.onChange.accept(next);
        }
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!this.active || !this.visible) {
            return false;
        }
        if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER || event.key() == InputConstants.KEY_SPACE) {
            this.onChange.accept(!this.rightSelected);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        output.add(NarratedElementType.TITLE, this.narration);
        this.defaultButtonNarrationText(output);
    }
}
