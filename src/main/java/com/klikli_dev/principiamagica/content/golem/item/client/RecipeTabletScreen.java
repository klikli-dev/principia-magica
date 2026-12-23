// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.item.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.golem.item.RecipeTabletItem;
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
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.List;

/**
 * The pattern of a Recipe Tablet: a ghost 3x3 grid that holds one item per cell, the recipe's result as a preview, and a clear button.
 * <p>
 * The cells are not slots. A click with an item on the cursor sets the cell to one of that item, a click with no item clears it, and a right
 * click clears it. JEI can drag an item onto a cell, see {@code RecipeTabletGhostHandler}. Every edit is sent as a {@link TabletAction}, and
 * the server checks the Stylus and writes the recipe.
 * <p>
 * Without a Stylus in the inventory the screen is read-only: the grid and the button show, and a line explains that a Stylus writes the pattern.
 */
public class RecipeTabletScreen extends AbstractContainerScreen<RecipeTabletMenu> {

    public static final int WIDTH = 176;
    public static final int HEIGHT = 140;

    /**
     * The size of a cell or the result slot, in pixels.
     */
    public static final int SLOT = 18;

    private static final int GRID_X = 30;
    private static final int GRID_Y = 22;
    private static final int GRID_SIZE = 3;
    private static final int RESULT_X = 116;
    private static final int RESULT_Y = 40;
    private static final int CLEAR_X = 16;
    private static final int CLEAR_Y = 100;
    private static final int CLEAR_WIDTH = 60;
    private static final int CLEAR_HEIGHT = 20;
    private static final int NOTE_Y = 124;

    /**
     * The screen's panel, cells, result and note. Drawn first, so the clear button draws over it.
     */
    private @Nullable Canvas canvas;

    public RecipeTabletScreen(RecipeTabletMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, WIDTH, HEIGHT);
    }

    /**
     * @return the cell's area on screen, cells in row order
     */
    public Rect area(int index) {
        return new Rect(this.leftPos + GRID_X + (index % GRID_SIZE) * SLOT, this.topPos + GRID_Y + (index / GRID_SIZE) * SLOT, SLOT, SLOT);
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
        this.canvas = new Canvas(this, this.leftPos, this.topPos, this.imageWidth, this.imageHeight);
        this.addRenderableWidget(this.canvas);
        this.addRenderableWidget(Button.builder(Component.translatable("gui.principiamagica.recipe_tablet.clear"), button -> this.clear())
                .bounds(this.leftPos + CLEAR_X, this.topPos + CLEAR_Y, CLEAR_WIDTH, CLEAR_HEIGHT).build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.minecraft != null && this.minecraft.player != null && !this.menu.stillValid(this.minecraft.player)) {
            this.onClose();
        }
    }

    /**
     * A click on a cell edits it: with an item on the cursor the cell takes one of it, with no item the cell clears. A right click clears.
     * Clicks are ignored without a Stylus.
     */
    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        for (int index = 0; index < TabletRecipe.SIZE; index++) {
            Rect cell = this.area(index);
            if (cell.contains(event.x(), event.y())) {
                if (event.button() == 0) {
                    ItemStack cursor = this.menu.getCarried();
                    this.set(index, cursor);
                } else if (event.button() == 1) {
                    this.set(index, ItemStack.EMPTY);
                }
                return true;
            }
        }

        return super.mouseClicked(event, doubleClick);
    }

    /**
     * Sets the cell to one of the stack's item, from a JEI drag or a click with the item on the cursor. An empty stack clears the cell.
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
     * The cell's pattern, as the tablet holds it now.
     */
    List<ItemStack> pattern() {
        return this.menu.pattern();
    }

    /**
     * The result the tablet makes, or empty if it is blank or makes nothing.
     */
    ItemStack result() {
        return RecipeTabletItem.recipeOf(this.menu.tablet()).result();
    }

    /**
     * The panel, the grid, the result and the note. A plain widget, so the screen's clicks reach its own cells first.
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

            Font font = Minecraft.getInstance().font;
            graphics.text(font, this.screen.title, this.getX() + (this.getWidth() - font.width(this.screen.title)) / 2, this.getY() + 8,
                    GuiStyles.TEXT_PRIMARY, false);

            List<ItemStack> pattern = this.screen.pattern();
            for (int index = 0; index < TabletRecipe.SIZE; index++) {
                Rect cell = this.screen.area(index);
                drawSlot(graphics, cell.x(), cell.y(), pattern.get(index));
            }

            graphics.text(font, ">", this.getX() + RESULT_X - 14, this.getY() + RESULT_Y + 5, GuiStyles.TEXT_PRIMARY, false);
            drawSlot(graphics, this.getX() + RESULT_X, this.getY() + RESULT_Y, this.screen.result());

            if (!this.screen.menu.hasStylus()) {
                Component note = Component.translatable("gui.principiamagica.recipe_tablet.needs_stylus");
                graphics.text(font, font.plainSubstrByWidth(note.getString(), this.getWidth() - 16),
                        this.getX() + 8, this.getY() + NOTE_Y, GuiStyles.TEXT_SECONDARY, false);
            }
        }

        private static void drawSlot(GuiGraphicsExtractor graphics, int x, int y, ItemStack stack) {
            GuiStyles.sprite("slot").extractRenderState(graphics, x, y, SLOT, SLOT);
            if (!stack.isEmpty()) {
                graphics.item(stack, x + 1, y + 1);
            }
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
