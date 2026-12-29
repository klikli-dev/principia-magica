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
import org.jspecify.annotations.Nullable;

/**
 * One ingredient of the preview: its icon in a slot, and a number in the corner. Missing ingredients show the missing count in red;
 * crafts-first ingredients show an 8x8 {@code icon_craft} badge in the upper left corner; overflow shows "+n".
 * The cell takes no clicks, so the wheel over it goes on to the scroll.
 */
final class IngredientCell extends AbstractWidget {

    /**
     * The warning colour: the number of an ingredient the workshop lacks.
     */
    static final int MISSING = 0xFFFF7A6E;
    /**
     * The warning colour for missing text inside the recessed clay inset.
     */
    static final int MISSING_TEXT = GuiStyles.INSET_PROBLEM;
    static final int ENOUGH = OrderBoardCell.COUNT_TEXT;
    private static final int BADGE_SIZE = 8;

    private ItemStack stack = ItemStack.EMPTY;
    private String text = "";
    private int colour = ENOUGH;
    private boolean crafted;

    IngredientCell(int x, int y, int size) {
        super(x, y, size, size, Component.empty());
        this.active = false;
    }

    /**
     * Sets the cell's item, corner text, colour, craft badge and tooltip directly.
     */
    void show(@Nullable ItemStack stack, String text, int colour, boolean crafted, @Nullable Component tooltip) {
        this.stack = stack == null ? ItemStack.EMPTY : stack;
        this.text = text;
        this.colour = colour;
        this.crafted = crafted;
        this.setTooltip(tooltip == null ? null : Tooltip.create(tooltip));
    }

    /**
     * Shows an ingredient, or clears the cell for a null row. Kept stock and deposit-only hints are appended to the tooltip when relevant.
     *
     * @param row the ingredient, or null for an empty cell
     */
    void show(WorkshopPreview.@Nullable Row row) {
        if (row == null) {
            this.show(ItemStack.EMPTY, "", ENOUGH, false, null);
            return;
        }
        int missing = row.missing();
        Component name = row.stack().getHoverName();
        Component tooltip = missing > 0
                ? Component.translatable("gui.principiamagica.workshop.board.preview.ingredient.missing", name, row.available(), row.needed(), missing)
                : Component.translatable("gui.principiamagica.workshop.board.preview.ingredient", name, row.available(), row.needed());
        if (row.kept() > 0) {
            tooltip = tooltip.copy().append(Component.literal("\n")).append(
                    Component.translatable("gui.principiamagica.workshop.board.preview.kept", row.kept()));
        }
        if (missing > 0 && row.inDeposit() > 0) {
            tooltip = tooltip.copy().append(Component.literal("\n")).append(
                    Component.translatable("gui.principiamagica.workshop.board.preview.in_deposit", row.inDeposit()));
        }
        this.show(row.stack(), Integer.toString(missing > 0 ? missing : row.needed()), missing > 0 ? MISSING : ENOUGH, false, tooltip);
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int size = this.getWidth();
        GuiStyles.sprite("slot").extractRenderState(graphics, this.getX(), this.getY(), size, size);
        if (!this.stack.isEmpty()) {
            graphics.item(this.stack, this.getX() + 1, this.getY() + 1);
        }
        if (this.crafted) {
            GuiStyles.sprite("icon_craft").extractRenderState(graphics, this.getX(), this.getY(), BADGE_SIZE, BADGE_SIZE);
        }
        if (!this.text.isEmpty()) {
            var font = Minecraft.getInstance().font;
            graphics.text(font, this.text, this.getX() + size - 1 - font.width(this.text),
                    this.getY() + size - 9, this.colour, true);
        }
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }
}
