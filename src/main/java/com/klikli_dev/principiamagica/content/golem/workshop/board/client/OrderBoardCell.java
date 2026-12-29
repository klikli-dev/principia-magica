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
    private boolean partial;
    private boolean selected;
    private boolean favourite;

    OrderBoardCell(int x, int y, int size, Consumer<ItemStack> onPick, IntConsumer onWheel) {
        super(x, y, size, size, Component.empty());
        this.onPick = onPick;
        this.onWheel = onWheel;
    }

    /**
     * Shows the item of the cell, its stock, and its state, and sets the tooltip with the name and the stock. A stock of -1 is not counted yet: the
     * cell shows no number, and never a zero. A partial stock is one some containers the workshop keeps are not loaded for, so it is a lower bound
     * and the number shows a plus sign.
     */
    void show(ItemStack shown, int stock, boolean partial, boolean isSelected, boolean isFavourite) {
        this.stack = shown;
        this.count = stock;
        this.partial = partial;
        this.selected = isSelected;
        this.favourite = isFavourite;
        Component name = shown.getHoverName();
        Component tooltip = stock < 0
                ? Component.translatable("gui.principiamagica.workshop.board.craft.cell.counting", name)
                : partial
                ? Component.translatable("gui.principiamagica.workshop.board.craft.cell.partial", name, stock)
                : Component.translatable("gui.principiamagica.workshop.board.craft.cell", name, stock);
        this.setTooltip(shown.isEmpty() ? null : Tooltip.create(tooltip));
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int size = this.getWidth();
        GuiStyles.sprite("slot").extractRenderState(graphics, this.getX(), this.getY(), size, size);
        if (!this.stack.isEmpty()) {
            graphics.item(this.stack, this.getX() + 1, this.getY() + 1);
        }

        if (this.count > 0) {
            String text = compact(this.count) + (this.partial ? "+" : "");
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

    /**
     * The count as the cell shows it: the number, or thousands with a k, so that it fits the slot. The tooltip has the exact count.
     *
     * @param count the count, above zero
     * @return the count's text, at most four characters long
     */
    static String compact(int count) {
        return count < 1000 ? Integer.toString(count) : (count / 1000) + "k";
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
