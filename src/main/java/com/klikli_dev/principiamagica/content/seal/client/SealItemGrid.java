// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/**
 * A scrolling grid of items, with a scrollbar at its right. Only the cells in view exist: the grid keeps one cell per visible slot, and a scroll
 * changes the items the cells show, not their number. The mouse wheel and the scrollbar's thumb scroll it by rows.
 * <p>
 * The grid takes the clicks of its whole area itself: a click on the scrollbar scrolls, a click on a cell with an item picks that item, and
 * a click elsewhere in the grid does nothing. The cells only draw and show their tooltips. So the grid answers a click the same way whatever
 * the order of its children, and the cells behind it never miss one. The page adds the grid and its cells with {@link #widgets()}.
 */
public final class SealItemGrid extends AbstractWidget {

    private static final int GAP = SealLayout.SCROLL_GAP;
    private static final int BAR_WIDTH = SealLayout.SCROLL_BAR_WIDTH;
    /**
     * The light fill of a cell under the mouse, drawn over the slot and under the item.
     */
    static final int HOVER_FILL = 0x33FFFFFF;

    private final int columns;
    private final int rows;
    private final List<Cell> cells;
    private Consumer<ItemStack> onPick;
    private final Component clearLine;
    private List<ItemStack> entries = List.of();
    private Predicate<ItemStack> highlighted = stack -> false;
    private @Nullable Component message;
    private int firstRow;
    private boolean dragging;

    /**
     * Creates the grid at the absolute position. The cells are created here, so {@link #widgets()} returns them with the grid.
     *
     * @param x       the left edge of the cells
     * @param y       the top edge of the cells
     * @param columns the cells per row
     * @param rows    the rows in view
     * @param onPick    what a click on an item does, with a copy of the item
     * @param clearLine the grey line under the name of the selected item, which says what a second click does
     */
    public SealItemGrid(int x, int y, int columns, int rows, Consumer<ItemStack> onPick, Component clearLine) {
        super(x, y, columns * SealLayout.SLOT + GAP + BAR_WIDTH, rows * SealLayout.SLOT, Component.empty());
        this.columns = columns;
        this.rows = rows;
        this.onPick = onPick;
        this.clearLine = clearLine;
        this.cells = new ArrayList<>();
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                this.cells.add(new Cell(x + column * SealLayout.SLOT, y + row * SealLayout.SLOT));
            }
        }
    }

    /**
     * @return the grid and its cells, to be added to the page in this order. The grid draws the scrollbar behind the cells, and takes the clicks.
     */
    public List<AbstractWidget> widgets() {
        List<AbstractWidget> widgets = new ArrayList<>();
        widgets.add(this);
        widgets.addAll(this.cells);
        return widgets;
    }

    /**
     * Sets what a click on an item does. The page sets it on every build, so a kept grid acts on the current state.
     */
    public void setOnPick(Consumer<ItemStack> pick) {
        this.onPick = pick;
    }

    /**
     * Sets the message drawn in the middle of the grid while it has no items, or null for none.
     */
    public void setMessage(@Nullable Component text) {
        this.message = text;
        this.syncCells();
    }

    /**
     * @return whether the grid draws its message: a message is set, and the grid has no items
     */
    public boolean showsMessage() {
        return this.message != null && this.entries.isEmpty();
    }

    /**
     * @return the widgets the page draws for the grid, in the order the page adds them: the grid, then the cells that are visible. While the grid
     * draws its message no cell is visible, because a cell paints its slot over whatever is drawn under it.
     */
    public List<AbstractWidget> drawnWidgets() {
        List<AbstractWidget> drawn = new ArrayList<>();
        for (AbstractWidget widget : this.widgets()) {
            if (widget.visible) {
                drawn.add(widget);
            }
        }
        return drawn;
    }

    /**
     * Hides the cells while the message is drawn, so that the message is drawn over the plain page and not over the slot frames.
     */
    private void syncCells() {
        boolean hide = this.showsMessage();
        for (Cell cell : this.cells) {
            cell.visible = !hide;
        }
    }

    /**
     * Sets the items the grid shows. The scroll stays where it is, unless the list became too short for it.
     */
    public void setEntries(List<ItemStack> newEntries) {
        this.entries = List.copyOf(newEntries);
        this.syncCells();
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
     * Sets which items are drawn with the selection frame, such as the one the seal shows.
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
        Minecraft client = Minecraft.getInstance();
        if (client != null) {
            // The dedicated server that runs the gametests has no client, so the click sound is only played with one.
            playButtonClickSound(client.getSoundManager());
        }
        this.onPick.accept(stack.copy());
    }

    /**
     * Gives each visible cell the item of its place in the current scroll, and its highlight and tooltip.
     */
    private void refresh() {
        for (int index = 0; index < this.cells.size(); index++) {
            int entry = (this.firstRow * this.columns) + index;
            ItemStack stack = entry < this.entries.size() ? this.entries.get(entry) : ItemStack.EMPTY;
            this.cells.get(index).show(stack, !stack.isEmpty() && this.highlighted.test(stack), this.clearLine);
        }
    }

    private int barX() {
        return this.getX() + this.columns * SealLayout.SLOT + GAP;
    }

    private boolean overBar(double mouseX, double mouseY) {
        return mouseX >= this.barX() && mouseX < this.barX() + BAR_WIDTH && mouseY >= this.getY() && mouseY < this.getY() + this.getHeight();
    }

    /**
     * @return the cell under the mouse, or null if the mouse is in the gap before the scrollbar or outside the cells
     */
    private @Nullable Cell cellAt(double mouseX, double mouseY) {
        int column = (int) Math.floor((mouseX - this.getX()) / SealLayout.SLOT);
        int row = (int) Math.floor((mouseY - this.getY()) / SealLayout.SLOT);
        if (column < 0 || column >= this.columns || row < 0 || row >= this.rows) {
            return null;
        }

        return this.cells.get(row * this.columns + column);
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

    /**
     * The grid answers a left click in its area itself, whatever its children, so the cells never need to. A click outside the area is not the
     * grid's.
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (!this.active || event.button() != 0 || !this.isMouseOver(event.x(), event.y())) {
            return false;
        }

        this.onClick(event, doubleClick);
        return true;
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        if (this.overBar(event.x(), event.y())) {
            this.dragging = true;
            this.scrollToBar(event.y());
            return;
        }

        Cell cell = this.cellAt(event.x(), event.y());
        if (cell != null && !cell.stack().isEmpty()) {
            this.pick(cell.stack());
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
     * Draws the message centred in the cells while the grid is empty, then the scrollbar: a track over the rows, and a thumb sized and placed by
     * the scroll. Nothing is drawn for the scrollbar while everything fits.
     */
    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        if (this.showsMessage()) {
            this.extractMessage(graphics);
        }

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

    /**
     * Draws the message in the middle of the cells, cut to their width.
     */
    private void extractMessage(GuiGraphicsExtractor graphics) {
        Font font = Minecraft.getInstance().font;
        int width = this.columns * SealLayout.SLOT;
        int height = this.rows * SealLayout.SLOT;
        String shown = font.plainSubstrByWidth(this.message.getString(), width - 8);
        graphics.text(font, shown, this.getX() + (width - font.width(shown)) / 2, this.getY() + (height - 8) / 2, GuiStyles.TEXT_SECONDARY, false);
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
    }

    /**
     * One visible cell: the slot's frame, the item in it, its hover fill and its selection frame, and its tooltip. It takes no clicks: the grid
     * answers them, see {@link SealItemGrid#mouseClicked}.
     */
    private static final class Cell extends AbstractWidget {

        private ItemStack stack = ItemStack.EMPTY;
        private boolean highlight;

        Cell(int x, int y) {
            super(x, y, SealLayout.SLOT, SealLayout.SLOT, Component.empty());
        }

        ItemStack stack() {
            return this.stack;
        }

        /**
         * Shows the item in the cell. The tooltip is its name; a selected cell adds a grey line saying that a second click clears the selection.
         */
        void show(ItemStack shown, boolean selected, Component clearLine) {
            this.stack = shown;
            this.highlight = selected;
            this.setTooltip(shown.isEmpty() ? null : Tooltip.create(tooltip(shown, selected, clearLine)));
        }

        private static Component tooltip(ItemStack shown, boolean selected, Component clearLine) {
            Component name = shown.getHoverName();
            if (!selected) {
                return name;
            }

            return Component.empty().append(name)
                    .append(Component.literal("\n"))
                    .append(clearLine.copy().withStyle(ChatFormatting.GRAY));
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            int left = this.getX();
            int top = this.getY();
            int right = left + SealLayout.SLOT;
            int bottom = top + SealLayout.SLOT;
            GuiStyles.sprite("slot").extractRenderState(graphics, left, top, SealLayout.SLOT, SealLayout.SLOT);
            if (this.isMouseOver(mouseX, mouseY)) {
                graphics.fill(left + 1, top + 1, right - 1, bottom - 1, HOVER_FILL);
            }
            if (this.highlight) {
                // A 1 pixel gold frame around the slot, on its outer edge, so the item at the inside is not covered.
                graphics.fill(left, top, right, top + 1, GuiStyles.GOLD);
                graphics.fill(left, bottom - 1, right, bottom, GuiStyles.GOLD);
                graphics.fill(left, top + 1, left + 1, bottom - 1, GuiStyles.GOLD);
                graphics.fill(right - 1, top + 1, right, bottom - 1, GuiStyles.GOLD);
            }
            if (!this.stack.isEmpty()) {
                graphics.item(this.stack, left + 1, top + 1);
            }
        }

        @Override
        public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }
}
