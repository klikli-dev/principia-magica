// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletLayout;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletMenu;
import com.klikli_dev.principiamagica.content.golem.item.TabletAction;
import com.klikli_dev.principiamagica.content.golem.job.crafting.TabletRecipe;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageTabletAction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The pattern of a Recipe Tablet: a ghost 3x3 grid that holds one item per cell, the recipe's result as a preview, a clear button, and the
 * player's inventory below, so an item can be picked up and clicked onto a cell.
 * <p>
 * The cells are not slots. A click with an item on the cursor sets the cell to one of that item; a click with no item, or a right click, clears
 * it. The cursor item is never used up. JEI can drag an item onto a cell, see {@code RecipeTabletGhostHandler}. Every edit is sent as a
 * {@link TabletAction}, and the server checks the Stylus and writes the recipe.
 * <p>
 * Without a Stylus in the inventory the screen is read-only: the grid and the clear button show, the button is disabled with its reason, and a
 * note explains that a Stylus writes the pattern.
 */
public class RecipeTabletScreen extends AbstractContainerScreen<RecipeTabletMenu> {

    public static final int WIDTH = RecipeTabletLayout.WIDTH;
    public static final int HEIGHT = RecipeTabletLayout.HEIGHT;

    private @Nullable Button clear;
    private final Cell[] cells = new Cell[TabletRecipe.SIZE];
    private @Nullable Result result;

    public RecipeTabletScreen(RecipeTabletMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, WIDTH, HEIGHT);
    }

    /**
     * @return the cell's area on screen, cells in row order
     */
    public Rect area(int index) {
        return new Rect(this.leftPos + RecipeTabletLayout.cellX(index), this.topPos + RecipeTabletLayout.cellY(index),
                RecipeTabletLayout.SLOT, RecipeTabletLayout.SLOT);
    }

    /**
     * @return the whole screen's area on screen, for JEI to keep its overlays off
     */
    public Rect bounds() {
        return new Rect(this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
    }

    @Override
    protected void init() {
        super.init();
        this.addRenderableWidget(new Canvas(this, this.leftPos, this.topPos, this.imageWidth, this.imageHeight));
        for (int index = 0; index < this.cells.length; index++) {
            Rect cell = this.area(index);
            this.cells[index] = new Cell(cell.x(), cell.y(), this, index);
            this.addRenderableWidget(this.cells[index]);
        }
        Rect resultArea = new Rect(this.leftPos + RecipeTabletLayout.RESULT_X, this.topPos + RecipeTabletLayout.RESULT_Y,
                RecipeTabletLayout.SLOT, RecipeTabletLayout.SLOT);
        this.result = new Result(resultArea.x(), resultArea.y(), this);
        this.addRenderableWidget(this.result);
        this.clear = this.addRenderableWidget(Button.builder(Component.translatable("gui.principiamagica.recipe_tablet.clear"), button -> this.clear())
                .bounds(this.leftPos + RecipeTabletLayout.CLEAR_X, this.topPos + RecipeTabletLayout.CLEAR_Y, RecipeTabletLayout.CLEAR_WIDTH,
                        RecipeTabletLayout.CLEAR_HEIGHT)
                .build());
        this.refreshHints();
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.minecraft != null && this.minecraft.player != null && !this.menu.stillValid(this.minecraft.player)) {
            this.onClose();
            return;
        }
        this.refreshHints();
    }

    /**
     * Updates the tooltips of the cells, the result and the clear button from the tablet as it is now.
     */
    private void refreshHints() {
        List<ItemStack> pattern = this.menu.pattern();
        for (int index = 0; index < this.cells.length; index++) {
            ItemStack stack = pattern.get(index);
            this.cells[index].setTooltip(stack.isEmpty() ? null : Tooltip.create(stack.getHoverName()));
        }

        ItemStack made = this.result();
        if (this.result != null) {
            this.result.setTooltip(made.isEmpty() ? null : Tooltip.create(Component.translatable("tooltip.principiamagica.recipe_tablet.result",
                    made.getHoverName(), made.getCount())));
        }

        if (this.clear != null) {
            boolean blank = pattern.stream().allMatch(ItemStack::isEmpty);
            Component reason = !this.menu.hasStylus()
                    ? Component.translatable("gui.principiamagica.recipe_tablet.needs_stylus")
                    : blank ? Component.translatable("gui.principiamagica.recipe_tablet.nothing_to_clear") : null;
            this.clear.active = reason == null;
            this.clear.setTooltip(reason == null ? null : Tooltip.create(reason));
        }
    }

    /**
     * A click on a cell edits it: with an item on the cursor the cell takes one of it, with no item the cell clears. A right click clears.
     * Clicks on the cells are ignored without a Stylus; the rest of the screen works as usual.
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (int index = 0; index < TabletRecipe.SIZE; index++) {
            Rect cell = this.area(index);
            if (cell.contains(event.x(), event.y())) {
                if (event.button() == 0) {
                    this.set(index, this.menu.getCarried());
                } else if (event.button() == 1) {
                    this.set(index, ItemStack.EMPTY);
                }
                return true;
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    /**
     * Sets the cell to one of the stack's item, from a JEI drag or a click with the item on the cursor. An empty stack clears the cell. The item on
     * the cursor stays there: the edit only copies one of it.
     */
    public void set(int index, ItemStack stack) {
        if (this.menu.hasStylus()) {
            send(new TabletAction(TabletAction.Kind.SET_CELL, index, stack));
        }
    }

    private void clear() {
        if (this.menu.hasStylus()) {
            send(new TabletAction(TabletAction.Kind.CLEAR, 0, ItemStack.EMPTY));
        }
    }

    private static void send(TabletAction action) {
        Networking.sendToServer(new MessageTabletAction(action));
    }

    /**
     * @return the pattern of the tablet, as it is now
     */
    List<ItemStack> pattern() {
        return this.menu.pattern();
    }

    /**
     * @return the result the tablet makes, or empty if it is blank or makes nothing
     */
    ItemStack result() {
        return RecipeTabletItem.recipeOf(this.menu.tablet()).result();
    }

    /**
     * The note under the clear button: why the pattern cannot be written, or that it makes nothing. Empty when there is nothing to say.
     */
    @Nullable Component note() {
        if (!this.menu.hasStylus()) {
            return Component.translatable("gui.principiamagica.recipe_tablet.needs_stylus");
        }

        boolean blank = this.pattern().stream().allMatch(ItemStack::isEmpty);
        if (!blank && this.result().isEmpty()) {
            return Component.translatable("gui.principiamagica.recipe_tablet.makes_nothing");
        }
        return null;
    }

    /**
     * A plain widget that draws the screen's panels, the cells, the result and the note. Behind the other widgets.
     */
    private static final class Canvas extends AbstractWidget {

        private final RecipeTabletScreen screen;

        private Canvas(RecipeTabletScreen screen, int x, int y, int width, int height) {
            super(x, y, width, height, Component.empty());
            this.screen = screen;
            this.active = false;
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
            GuiStyles.sprite("panel").extractRenderState(graphics, this.getX(), this.getY(), this.getWidth(), this.getHeight());
            GuiStyles.sprite("inventory_panel").extractRenderState(graphics, this.getX() + RecipeTabletLayout.PLAYER_X - 4,
                    this.getY() + RecipeTabletLayout.MAIN_Y - 6, RecipeTabletLayout.PLAYER_COLUMNS * RecipeTabletLayout.SLOT + 8,
                    RecipeTabletLayout.HOTBAR_Y + RecipeTabletLayout.SLOT + 4 - (RecipeTabletLayout.MAIN_Y - 6));

            Font font = Minecraft.getInstance().font;
            graphics.text(font, this.screen.title, this.getX() + (this.getWidth() - font.width(this.screen.title)) / 2,
                    this.getY() + RecipeTabletLayout.TITLE_Y, GuiStyles.TEXT_PRIMARY, false);

            List<ItemStack> pattern = this.screen.pattern();
            for (int index = 0; index < TabletRecipe.SIZE; index++) {
                drawSlot(graphics, font, this.getX() + RecipeTabletLayout.cellX(index), this.getY() + RecipeTabletLayout.cellY(index),
                        pattern.get(index));
            }

            graphics.text(font, ">", this.getX() + RecipeTabletLayout.ARROW_X, this.getY() + RecipeTabletLayout.RESULT_Y + 5,
                    GuiStyles.TEXT_PRIMARY, false);
            drawSlot(graphics, font, this.getX() + RecipeTabletLayout.RESULT_X, this.getY() + RecipeTabletLayout.RESULT_Y, this.screen.result());

            Component note = this.screen.note();
            if (note != null) {
                List<FormattedCharSequence> lines = font.split(note, RecipeTabletLayout.NOTE_WIDTH);
                int color = this.screen.menu.hasStylus() ? GuiStyles.TEXT_SECONDARY : GuiStyles.TEXT_PRIMARY;
                for (int line = 0; line < Math.min(lines.size(), RecipeTabletLayout.NOTE_LINES); line++) {
                    graphics.text(font, lines.get(line), this.getX() + RecipeTabletLayout.NOTE_X,
                            this.getY() + RecipeTabletLayout.NOTE_Y + line * RecipeTabletLayout.LINE_HEIGHT, color, false);
                }
            }
        }

        /**
         * A slot's background, its item, and the item's count when there is more than one.
         */
        private static void drawSlot(GuiGraphicsExtractor graphics, Font font, int x, int y, ItemStack stack) {
            GuiStyles.sprite("slot").extractRenderState(graphics, x, y, RecipeTabletLayout.SLOT, RecipeTabletLayout.SLOT);
            if (!stack.isEmpty()) {
                graphics.item(stack, x + 1, y + 1);
                if (stack.getCount() > 1) {
                    String count = String.valueOf(stack.getCount());
                    graphics.text(font, count, x + RecipeTabletLayout.SLOT - font.width(count) - 1, y + RecipeTabletLayout.SLOT - 8,
                            GuiStyles.TEXT_ON_DARK, true);
                }
            }
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }

    /**
     * A cell: a transparent hover area with the item's tooltip. Its clicks are taken by the screen first, see {@link #mouseClicked}.
     */
    private static final class Cell extends AbstractWidget {

        private Cell(int x, int y, RecipeTabletScreen screen, int index) {
            super(x, y, RecipeTabletLayout.SLOT, RecipeTabletLayout.SLOT, Component.empty());
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }

    /**
     * The result preview's hover area, with the result's tooltip.
     */
    private static final class Result extends AbstractWidget {

        private Result(int x, int y, RecipeTabletScreen screen) {
            super(x, y, RecipeTabletLayout.SLOT, RecipeTabletLayout.SLOT, Component.empty());
        }

        @Override
        protected void extractWidgetRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
        }
    }

    /**
     * A rectangle on screen, for the cells and the screen's bounds.
     *
     * @param x      the left edge
     * @param y      the top edge
     * @param width  the width
     * @param height the height
     */
    public record Rect(int x, int y, int width, int height) {

        /**
         * @return true if the point is inside the rectangle, its right and bottom edges excluded
         */
        public boolean contains(double pointX, double pointY) {
            return pointX >= this.x && pointX < this.x + this.width && pointY >= this.y && pointY < this.y + this.height;
        }
    }
}
