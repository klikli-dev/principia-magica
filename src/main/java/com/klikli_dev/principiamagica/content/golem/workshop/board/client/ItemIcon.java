// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

/**
 * An item in a slot of the board, drawn without taking clicks: a row of a list shows its icon this way. An optional 8x8 sprite badge can be drawn
 * on the slot's lower right corner (e.g. {@code icon_to_player}).
 */
final class ItemIcon extends AbstractWidget {

    private static final int BADGE_SIZE = 8;

    private final ItemStack stack;
    private final @Nullable String cornerBadge;

    ItemIcon(int x, int y, int size, ItemStack stack) {
        this(x, y, size, stack, null);
    }

    ItemIcon(int x, int y, int size, ItemStack stack, @Nullable String cornerBadge) {
        super(x, y, size, size, Component.empty());
        this.stack = stack;
        this.cornerBadge = cornerBadge;
        this.active = false;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int size = this.getWidth();
        GuiStyles.sprite("slot").extractRenderState(graphics, this.getX(), this.getY(), size, size);
        if (!this.stack.isEmpty()) {
            graphics.item(this.stack, this.getX() + 1, this.getY() + 1);
        }
        if (this.cornerBadge != null) {
            GuiStyles.sprite(this.cornerBadge).extractRenderState(graphics,
                    this.getX() + size - BADGE_SIZE, this.getY() + size - BADGE_SIZE, BADGE_SIZE, BADGE_SIZE);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
