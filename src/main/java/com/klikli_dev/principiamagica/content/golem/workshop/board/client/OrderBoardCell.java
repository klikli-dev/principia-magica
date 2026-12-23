// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.function.IntConsumer;
import java.util.function.Consumer;

/**
 * One visible craftable of the order board's grid: the slot, its item, the stock the workshop counts for it, the selection frame, and a favourite
 * mark. A click selects the item; the mouse wheel over it scrolls the grid by rows, through {@link #onWheel}.
 */
final class OrderBoardCell extends AbstractWidget {

    /**
     * The colour of the selection frame and the favourite mark: the warm gold of the stylus highlights.
     */
    static final int SELECTED = 0xFFFFD76A;
    static final int COUNT_TEXT = 0xFFF6E2B8;

    private final Consumer<ItemStack> onPick;
    private final IntConsumer onWheel;
    private ItemStack stack = ItemStack.EMPTY;
    private int count;
    private boolean selected;
    private boolean favourite;

    OrderBoardCell(int x, int y, int size, Consumer<ItemStack> onPick, IntConsumer onWheel) {
        super(x, y, size, size, Component.empty());
        this.onPick = onPick;
        this.onWheel = onWheel;
    }

    /**
     * Shows the item of the cell, its stock, and its state, and sets the tooltip with the name and the stock.
     */
    void show(ItemStack shown, int stock, boolean isSelected, boolean isFavourite) {
        this.stack = shown;
        this.count = stock;
        this.selected = isSelected;
        this.favourite = isFavourite;
        this.setTooltip(shown.isEmpty() ? null
                : Tooltip.create(Component.translatable("gui.principiamagica.workshop.board.craft.cell", shown.getHoverName(), stock)));
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int size = this.getWidth();
        GuiStyles.sprite("slot").extractRenderState(graphics, this.getX(), this.getY(), size, size);
        if (!this.stack.isEmpty()) {
            graphics.item(this.stack, this.getX() + 1, this.getY() + 1);
        }

        if (this.count > 0) {
            String text = Integer.toString(this.count);
            graphics.text(Minecraft.getInstance().font, text, this.getX() + size - 1 - Minecraft.getInstance().font.width(text),
                    this.getY() + size - 9, COUNT_TEXT, true);
        }

        if (this.selected) {
            int x = this.getX();
            int y = this.getY();
            graphics.fill(x, y, x + size, y + 1, SELECTED);
            graphics.fill(x, y + size - 1, x + size, y + size, SELECTED);
            graphics.fill(x, y, x + 1, y + size, SELECTED);
            graphics.fill(x + size - 1, y, x + size, y + size, SELECTED);
        }

        if (this.favourite) {
            graphics.fill(this.getX() + 1, this.getY() + 1, this.getX() + 4, this.getY() + 4, SELECTED);
        }
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (!this.stack.isEmpty()) {
            this.onPick.accept(this.stack);
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }

        this.onWheel.accept(scrollY < 0 ? 1 : -1);
        return true;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
