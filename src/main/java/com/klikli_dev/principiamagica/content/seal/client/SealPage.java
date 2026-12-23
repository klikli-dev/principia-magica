// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;
import com.klikli_dev.codedefinedgui.api.screen.page.PageContext;
import com.klikli_dev.codedefinedgui.api.screen.page.Tab;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.widget.GuiSpriteWidget;
import com.klikli_dev.codedefinedgui.api.widget.ItemIconWidget;
import com.klikli_dev.codedefinedgui.api.widget.LabelWidget;
import com.klikli_dev.codedefinedgui.api.widget.tab.TabIcon;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Base for the pages of the seal screen, one per mode. A page builds its widgets when the screen is built, and adds them when it is shown.
 * The screen is rebuilt whenever the server sends a new config or the player changes the selection, so a page always shows the state it was
 * built from.
 * <p>
 * Slot cells are not widgets: a click on a cell is handled by {@link SealScreen}, and a dropped ingredient (from the cursor or from JEI) goes
 * through the cell's {@link Cell#drop()} action. The item drawn in a cell never takes clicks.
 */
abstract class SealPage implements Tab {

    /**
     * A slot cell of a page, in screen coordinates.
     *
     * @param x      the left edge
     * @param y      the top edge
     * @param drop   the action an item dropped on the empty cell becomes, or null if the cell takes no items
     * @param select the action a click on the cell runs with an empty cursor, or null if the click does nothing
     */
    record Cell(int x, int y, Function<ItemStack, SealAction> drop, Runnable select) {
    }

    protected final SealScreen screen;
    protected final ContentRect bounds;
    protected final StyleContext style;
    private final TabIcon icon;
    private final Component title;
    private final List<AbstractWidget> widgets = new ArrayList<>();
    private final List<Cell> cells = new ArrayList<>();

    protected SealPage(SealScreen screen, ContentRect bounds, StyleContext style, Component title, ItemStack iconStack) {
        this.screen = screen;
        this.bounds = bounds;
        this.style = style;
        this.title = title;
        this.icon = (graphics, x, y) -> graphics.item(iconStack, x, y);
    }

    @Override
    public Component title() {
        return this.title;
    }

    @Override
    public TabIcon icon() {
        return this.icon;
    }

    @Override
    public void show(PageContext context) {
        for (AbstractWidget widget : this.widgets) {
            context.widgets().add(widget);
        }
    }

    /**
     * @return the slot cells of the page, in screen coordinates
     */
    List<Cell> cells() {
        return this.cells;
    }

    protected SealConfig config() {
        return this.screen.config();
    }

    protected void send(SealAction action) {
        this.screen.send(action);
    }

    /**
     * The content area's coordinates, as absolute screen coordinates.
     */
    protected int x(int relative) {
        return this.bounds.x() + relative;
    }

    protected int y(int relative) {
        return this.bounds.y() + relative;
    }

    protected <T extends AbstractWidget> T add(T widget) {
        this.widgets.add(widget);
        return widget;
    }

    /**
     * The title line of the page, in the page's own style.
     */
    protected void addTitle(Component text, int width) {
        this.add(new LabelWidget(this.x(0), this.y(SealLayout.TITLE.y()), width, SealLayout.TITLE_HEIGHT, () -> text)
                .withStyle(this.style)
                .withMaxLines(1));
    }

    /**
     * A slot with a frame and the item it shows, at the content-relative position. The frame is the golem GUI's slot sprite.
     *
     * @param cell   the cell, in screen coordinates, see {@link #cell}
     * @param shown  the item the slot shows
     */
    protected void addSlot(Cell cell, Supplier<ItemStack> shown) {
        this.cells.add(cell);
        this.add(new GuiSpriteWidget(cell.x(), cell.y(), GuiStyles.sprite("slot")));
        this.add(new ItemIconWidget(cell.x() + 1, cell.y() + 1, 16, shown));
    }

    /**
     * Adds a cell at the content-relative position, of the size of a slot.
     */
    protected Cell cell(int relativeX, int relativeY, Function<ItemStack, SealAction> drop, Runnable select) {
        return new Cell(this.x(relativeX), this.y(relativeY), drop, select);
    }

    /**
     * An empty cell that takes dropped items. A click with an empty cursor does nothing.
     */
    protected Cell dropCell(int relativeX, int relativeY, Function<ItemStack, SealAction> drop) {
        return this.cell(relativeX, relativeY, drop, null);
    }

}
