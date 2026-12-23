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
import com.klikli_dev.codedefinedgui.api.widget.TooltipAreaWidget;
import com.klikli_dev.codedefinedgui.api.widget.tab.TabIcon;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.seal.SealAction;
import com.klikli_dev.principiamagica.content.seal.SealConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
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
 * <p>
 * Every text that can be cut short has a tooltip with the full text, and every button has a tooltip.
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
     * The title of the page, in the title band at the top. Its full text is the tooltip, in case the width cuts it.
     */
    protected void addTitle(Component text, int width) {
        SealLayout.Box band = SealLayout.TITLE_BAND;
        this.add(new LabelWidget(this.x(band.x()), this.y(SealLayout.TITLE_TEXT_Y), width, SealLayout.TEXT_HEIGHT, () -> text)
                .withStyle(this.style)
                .withMaxLines(1));
        this.add(new TooltipAreaWidget(this.x(band.x()), this.y(band.y()), width, band.height(), text));
    }

    /**
     * One line of text in a box. The text is cut to the box's width, and the tooltip is the full text.
     */
    protected void addText(SealLayout.Box box, Component text, Component tooltip) {
        this.add(new LabelWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), () -> text)
                .withStyle(this.style)
                .withMaxLines(1));
        this.add(new TooltipAreaWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), tooltip));
    }

    /**
     * A panel of the golem's inset sprite, at the content-relative box.
     */
    protected void addFrame(SealLayout.Box box) {
        this.add(new GuiSpriteWidget(this.x(box.x()), this.y(box.y()), box.width(), box.height(), GuiStyles.sprite("inset")));
    }

    /**
     * A text button in the golem's look, at the content-relative box. The tooltip explains the button.
     */
    protected SealTextButton textButton(SealLayout.Box box, Component label, Component tooltip, boolean active, Runnable onPress) {
        SealTextButton button = this.add(new SealTextButton(this.x(box.x()), this.y(box.y()), box.width(), box.height(), label, onPress));
        button.active = active;
        button.setTooltip(Tooltip.create(tooltip));
        return button;
    }

    /**
     * A slot with a frame and the item it shows, at the cell's position. The frame is the golem GUI's slot sprite.
     *
     * @param cell  the cell, in screen coordinates, see {@link #cell}
     * @param shown the item the slot shows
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

    /**
     * Draws one row of a list: the row's highlight, then the label cut to the row's width. The label's full text is the row's tooltip.
     */
    static void drawRow(GuiGraphicsExtractor graphics, Component label, int x, int y, int width, int height, boolean highlighted, int textColor) {
        Font font = Minecraft.getInstance().font;
        if (highlighted) {
            graphics.fill(x, y, x + width, y + height, GuiStyles.ROW_HIGHLIGHT);
        }
        String shown = font.plainSubstrByWidth(label.getString(), width - 8);
        graphics.text(font, shown, x + 4, y + (height - 8) / 2, textColor, false);
    }

    /**
     * @return the name of a tag or any identifier, readable: the path's words capitalised, without the namespace
     */
    static String readableName(Identifier id) {
        StringBuilder out = new StringBuilder();
        for (String word : id.getPath().replace('/', '_').split("_")) {
            if (word.isEmpty()) {
                continue;
            }
            if (!out.isEmpty()) {
                out.append(' ');
            }
            out.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        }
        return out.toString();
    }
}
