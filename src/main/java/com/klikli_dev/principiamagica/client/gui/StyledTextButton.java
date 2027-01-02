// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.InputWithModifiers;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * A text button styled with the mod's clay-tablet/faience {@code button} sprites, supporting hover, focus, disabled
 * states, keyboard activation and standard button narration.
 */
public class StyledTextButton extends AbstractButton {

    /**
     * The label of a disabled button: darker than {@link GuiStyles#TEXT_DISABLED}, which is too light on the grey
     * disabled sprite (same colour as the seal buttons).
     */
    private static final int DISABLED_TEXT = 0xFF5C4336;

    private final Consumer<StyledTextButton> onPress;

    public StyledTextButton(int x, int y, int width, int height, Component message, Runnable onPress) {
        this(x, y, width, height, message, button -> onPress.run());
    }

    public StyledTextButton(int x, int y, int width, int height, Component message,
                            Consumer<StyledTextButton> onPress) {
        super(x, y, width, height, message);
        this.onPress = onPress;
    }

    @Override
    public void onPress(InputWithModifiers input) {
        this.onPress.accept(this);
    }

    @Override
    protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        String sprite;
        if (!this.active) {
            sprite = "button_disabled";
        } else if (this.isHoveredOrFocused()) {
            sprite = "button_hover";
        } else {
            sprite = "button";
        }
        GuiStyles.sprite(sprite).extractRenderState(graphics, this.getX(), this.getY(), this.getWidth(), this.getHeight());

        Font font = Minecraft.getInstance().font;
        String text = this.getMessage().getString();
        int color = this.active ? GuiStyles.TEXT_PRIMARY : DISABLED_TEXT;
        graphics.text(font, text,
                this.getX() + (this.getWidth() - font.width(text)) / 2,
                this.getY() + (this.getHeight() - font.lineHeight) / 2 + 1,
                color, false);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }
}
