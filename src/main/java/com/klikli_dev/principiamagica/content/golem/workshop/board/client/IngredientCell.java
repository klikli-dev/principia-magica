// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.workshop.board.WorkshopPreview;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * One ingredient of the preview: its icon in a slot, and a number in the corner. The number is the amount still missing when the workshop lacks
 * some of it, in the warning colour; otherwise it is the amount the crafts need. The tooltip gives the full numbers: the stock and the need.
 * The cell takes no clicks, so the wheel over it goes on to the scroll.
 */
final class IngredientCell extends AbstractWidget {

    /**
     * The warning colour: the number of an ingredient the workshop lacks.
     */
    static final int MISSING = 0xFFFF7A6E;
    static final int ENOUGH = OrderBoardCell.COUNT_TEXT;

    private ItemStack stack = ItemStack.EMPTY;
    private int needed;
    private int available;

    IngredientCell(int x, int y, int size) {
        super(x, y, size, size, Component.empty());
        this.active = false;
    }

    /**
     * Shows an ingredient, or clears the cell for a null row.
     *
     * @param row the ingredient, or null for an empty cell
     */
    void show(WorkshopPreview.Row row) {
        if (row == null) {
            this.stack = ItemStack.EMPTY;
            this.needed = 0;
            this.available = 0;
            this.setTooltip(null);
            return;
        }

        this.stack = row.stack();
        this.needed = row.needed();
        this.available = row.available();
        Component name = row.stack().getHoverName();
        Component tooltip = row.missing() > 0
                ? Component.translatable("gui.principiamagica.workshop.board.preview.ingredient.missing", name, this.available, this.needed,
                row.missing())
                : Component.translatable("gui.principiamagica.workshop.board.preview.ingredient", name, this.available, this.needed);
        // a player who sees the item in storage and a missing count is told why it is not taken
        if (row.kept() > 0) {
            tooltip = tooltip.copy().append(Component.literal("\n")).append(
                    Component.translatable("gui.principiamagica.workshop.board.preview.kept", row.kept()));
        }
        this.setTooltip(Tooltip.create(tooltip));
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int size = this.getWidth();
        GuiStyles.sprite("slot").extractRenderState(graphics, this.getX(), this.getY(), size, size);
        if (this.stack.isEmpty()) {
            return;
        }

        graphics.item(this.stack, this.getX() + 1, this.getY() + 1);
        int missing = Math.max(0, this.needed - this.available);
        String text = Integer.toString(missing > 0 ? missing : this.needed);
        int colour = missing > 0 ? MISSING : ENOUGH;
        graphics.text(Minecraft.getInstance().font, text, this.getX() + size - 1 - Minecraft.getInstance().font.width(text),
                this.getY() + size - 9, colour, true);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
