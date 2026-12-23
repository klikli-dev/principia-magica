// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * A scrolling grid of items, with a scrollbar at its right. Only the cells in view exist: the grid keeps one cell per visible slot, and a scroll
 * changes the items the cells show, not their number. The mouse wheel and the scrollbar's thumb scroll it by rows.
 * <p>
 * The grid is a widget of its own, which draws the scrollbar. Its cells are added with it, see {@link #widgets()}, so the page adds all of them.
 */
public final class SealItemGrid extends AbstractWidget {

    private static final int GAP = SealLayout.SCROLL_GAP;
    private static final int BAR_WIDTH = SealLayout.SCROLL_BAR_WIDTH;

    private final int columns;
    private final int rows;
    private final Consumer<ItemStack> onPick;
    private final List<Cell> cells;
    private List<ItemStack> entries = List.of();
    private Predicate<ItemStack> highlighted = stack -> false;
    private int firstRow;
    private boolean dragging;

    /**
     * Creates the grid at the absolute position. The cells are created here, so {@link #widgets()} returns them with the grid.
     *
     * @param x       the left edge of the cells
     * @param y       the top edge of the cells
     * @param columns the cells per row
     * @param rows    the rows in view
     * @param onPick  what a click on an item does, with a copy of the item
     */
    public SealItemGrid(int x, int y, int columns, int rows, Consumer<ItemStack> onPick) {
        super(x, y, columns * SealLayout.SLOT + GAP + BAR_WIDTH, rows * SealLayout.SLOT, Component.empty());
        this.columns = columns;
        this.rows = rows;
        this.onPick = onPick;
        this.cells = new ArrayList<>();
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                this.cells.add(new Cell(x + column * SealLayout.SLOT, y + row * SealLayout.SLOT, this::pick));
            }
        }
    }

    /**
     * @return the grid and its cells, to be added to the page in this order: the grid draws the scrollbar behind the cells
     */
    List<AbstractWidget> widgets() {
        List<AbstractWidget> widgets = new ArrayList<>();
        widgets.add(this);
        widgets.addAll(this.cells);
        return widgets;
    }

    /**
     * Sets the items the grid shows. The scroll stays where it is, unless the list became too short for it.
     */
    public void setEntries(List<ItemStack> newEntries) {
        this.entries = List.copyOf(newEntries);
        this.firstRow = Math.min(this.firstRow, this.maxFirstRow());
        this.refresh();
    }

    /**
     * @return the first row in view, counted from the top of the entries
     */
    public int firstRow() {
        return this.firstRow;
    }

    /**
     * Sets which items are drawn highlighted, such as the one a tag shows.
     */
    void setHighlighted(Predicate<ItemStack> predicate) {
        this.highlighted = predicate;
        this.refresh();
    }

    /**
     * @return the largest scroll row: the rows of the entries that do not fit the grid
     */
    private int maxFirstRow() {
        int total = (this.entries.size() + this.columns - 1) / this.columns;
        return Math.max(0, total - this.rows);
    }

    private void scrollBy(int rowsDelta) {
        this.firstRow = Math.max(0, Math.min(this.firstRow + rowsDelta, this.maxFirstRow()));
        this.refresh();
    }

    private void pick(ItemStack stack) {
        this.onPick.accept(stack.copy());
    }

    /**
     * Gives each visible cell the item of its place in the current scroll, and its highlight and tooltip.
     */
    private void refresh() {
        for (int index = 0; index < this.cells.size(); index++) {
            int entry = (this.firstRow * this.columns) + index;
            ItemStack stack = entry < this.entries.size() ? this.entries.get(entry) : ItemStack.EMPTY;
            this.cells.get(index).show(stack, !stack.isEmpty() && this.highlighted.test(stack));
        }
    }

    private int barX() {
        return this.getX() + this.columns * SealLayout.SLOT + GAP;
    }

    private boolean overBar(double mouseX, double mouseY) {
        return mouseX >= this.barX() && mouseX < this.barX() + BAR_WIDTH && mouseY >= this.getY() && mouseY < this.getY() + this.getHeight();
    }

    /**
     * Moves the first row so the thumb's centre is at the mouse's height.
     */
    private void scrollToBar(double mouseY) {
        int maxRow = this.maxFirstRow();
        if (maxRow <= 0) {
            return;
        }

        double fraction = (mouseY - this.getY()) / Math.max(1, this.getHeight());
        int row = (int) Math.round(fraction * maxRow);
        this.firstRow = Math.max(0, Math.min(row, maxRow));
        this.refresh();
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }

        this.scrollBy(scrollY < 0 ? 1 : -1);
        return true;
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (this.overBar(event.x(), event.y())) {
            this.dragging = true;
            this.scrollToBar(event.y());
        }
    }

    @Override
    public void onRelease(MouseButtonEvent event) {
        this.dragging = false;
    }

    @Override
    protected void onDrag(MouseButtonEvent event, double dragX, double dragY) {
        if (this.dragging) {
            this.scrollToBar(event.y());
        }
    }

    /**
     * Draws the scrollbar: a track over the rows, and a thumb sized and placed by the scroll. Nothing is drawn while everything fits.
     */
    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        int maxRow = this.maxFirstRow();
        if (maxRow <= 0) {
            return;
        }

        int barX = this.barX();
        int trackHeight = this.rows * SealLayout.SLOT;
        graphics.fill(barX, this.getY(), barX + BAR_WIDTH, this.getY() + trackHeight, GuiStyles.ROW_HIGHLIGHT);

        int totalRows = maxRow + this.rows;
        int thumbHeight = Math.max(8, trackHeight * this.rows / totalRows);
        int thumbTravel = trackHeight - thumbHeight;
        int thumbY = this.getY() + thumbTravel * this.firstRow / maxRow;
        graphics.fill(barX, thumbY, barX + BAR_WIDTH, thumbY + thumbHeight, GuiStyles.TEXT_SECONDARY);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }

    /**
     * One visible cell: the slot's frame, the item in it, its highlight, and its tooltip. A click picks the item.
     */
    private static final class Cell extends AbstractWidget {

        private final Consumer<ItemStack> onPick;
        private ItemStack stack = ItemStack.EMPTY;
        private boolean highlight;

        Cell(int x, int y, Consumer<ItemStack> onPick) {
            super(x, y, SealLayout.SLOT, SealLayout.SLOT, Component.empty());
            this.onPick = onPick;
        }

        void show(ItemStack shown, boolean highlighted) {
            this.stack = shown;
            this.highlight = highlighted;
            this.setTooltip(shown.isEmpty() ? null : Tooltip.create(shown.getHoverName()));
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            GuiStyles.sprite("slot").extractRenderState(graphics, this.getX(), this.getY(), SealLayout.SLOT, SealLayout.SLOT);
            if (this.highlight) {
                graphics.fill(this.getX() + 1, this.getY() + 1, this.getX() + SealLayout.SLOT - 1, this.getY() + SealLayout.SLOT - 1,
                        GuiStyles.ROW_HIGHLIGHT);
            }
            if (!this.stack.isEmpty()) {
                graphics.item(this.stack, this.getX() + 1, this.getY() + 1);
            }
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            if (!this.stack.isEmpty()) {
                this.onPick.accept(this.stack);
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }
}
