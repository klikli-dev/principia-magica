// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.coffer;

/**
 * The geometry of the coffer screen, in screen pixels relative to the menu's top left corner. The menu and the screen both read it, so the
 * slots sit on their frames and every frame sits inside its panel.
 * <p>
 * The screen is two panels with a gap between them, as in the golem screen. The coffer panel holds a title band above the slot grid. The
 * player inventory panel has the golem's size and padding, and sits centred below the coffer panel.
 * <p>
 * Padding is measured from the outer edge of a panel to the outer edge of a slot frame, so a grid has the same padding on every side. The
 * item of a slot sits {@link #ITEM_OFFSET} pixels inside its frame. The widest tier is 252 pixels wide and 240 tall, so it fits a 427x240
 * scaled screen.
 */
public final class CofferLayout {

    /**
     * The size of a slot frame, which is also the pitch of the grid.
     */
    public static final int SLOT_SIZE = 18;

    /**
     * The item of a slot sits this far inside its frame.
     */
    public static final int ITEM_OFFSET = 1;

    /**
     * The nine-slice border of the panel sprites. Nothing of the screen is drawn over the border.
     */
    public static final int BORDER = 8;

    /**
     * The padding of the coffer panel: from its outer edge to the frames on the left, right and bottom, and from the title band to the top
     * row of frames.
     */
    public static final int PADDING = 9;

    /**
     * The title band: its top, its height, and the space its text keeps from the band's sides. The name is text on the panel's own background.
     * A cartouche plate would need 17 pixels for its 9 pixel text, and the tallest tier has no room for that beside the player panel. The band
     * holds one 9 pixel line of text, with a pixel above and below it.
     */
    public static final int TITLE_Y = PADDING;
    public static final int TITLE_HEIGHT = 11;
    public static final int TITLE_TEXT_PADDING = 8;

    /**
     * The y of the top row of slot frames: below the title band, with {@link #PADDING} between them.
     */
    public static final int GRID_Y = TITLE_Y + TITLE_HEIGHT + PADDING;

    /**
     * The gap between the coffer panel and the player inventory panel.
     */
    public static final int PANEL_GAP = 4;

    public static final int PLAYER_COLUMNS = 9;
    public static final int PLAYER_ROWS = 3;

    /**
     * The gap between the main inventory and the hotbar, as in vanilla and the golem screen.
     */
    public static final int HOTBAR_GAP = 4;

    /**
     * The padding of the player inventory panel, as in vanilla and the golem screen.
     */
    public static final int PLAYER_PADDING = 7;

    /**
     * The player inventory panel. Its size is the golem screen's inventory panel: 176 by 90.
     */
    public static final int PLAYER_PANEL_WIDTH = 2 * PLAYER_PADDING + PLAYER_COLUMNS * SLOT_SIZE;
    public static final int PLAYER_PANEL_HEIGHT = PLAYER_PADDING + PLAYER_ROWS * SLOT_SIZE + HOTBAR_GAP + SLOT_SIZE + PLAYER_PADDING;

    private CofferLayout() {
    }

    /**
     * A rectangle of the screen, relative to the menu's top left corner.
     *
     * @param x      the left edge
     * @param y      the top edge
     * @param width  the width
     * @param height the height
     */
    public record Box(int x, int y, int width, int height) {

        /**
         * @return whether the point lies inside the rectangle. The right and bottom edges are outside, as in vanilla's click tests.
         */
        public boolean contains(double px, double py) {
            return px >= this.x && px < this.x + this.width && py >= this.y && py < this.y + this.height;
        }
    }

    /**
     * @return the width of the screen, the coffer panel's width: the grid's frames with {@link #PADDING} on each side.
     */
    public static int width(CofferTier tier) {
        return 2 * PADDING + SLOT_SIZE * tier.columns();
    }

    /**
     * @return the height of the coffer panel: the title band, the grid's frames and the padding below them.
     */
    public static int gridPanelHeight(CofferTier tier) {
        return GRID_Y + SLOT_SIZE * tier.rows() + PADDING;
    }

    /**
     * @return the height of the screen: the coffer panel, the gap and the player inventory panel.
     */
    public static int height(CofferTier tier) {
        return gridPanelHeight(tier) + PANEL_GAP + PLAYER_PANEL_HEIGHT;
    }

    /**
     * @return the coffer panel, which holds the title band and the slot grid.
     */
    public static Box gridPanel(CofferTier tier) {
        return new Box(0, 0, width(tier), gridPanelHeight(tier));
    }

    /**
     * @return the title band inside the coffer panel, between the border and the grid.
     */
    public static Box titleBand(CofferTier tier) {
        return new Box(PADDING, TITLE_Y, width(tier) - 2 * PADDING, TITLE_HEIGHT);
    }

    /**
     * @return the player inventory panel, centred below the coffer panel.
     */
    public static Box inventoryPanel(CofferTier tier) {
        return new Box((width(tier) - PLAYER_PANEL_WIDTH) / 2, gridPanelHeight(tier) + PANEL_GAP, PLAYER_PANEL_WIDTH, PLAYER_PANEL_HEIGHT);
    }

    /**
     * The strip between the two panels. It spans the width of the player inventory panel, the narrower of the two, so it lies under the coffer
     * panel. Its height is {@link #PANEL_GAP}.
     */
    public static Box gapStrip(CofferTier tier) {
        Box inventory = inventoryPanel(tier);
        return new Box(inventory.x(), gridPanelHeight(tier), inventory.width(), PANEL_GAP);
    }

    /**
     * The screen's outline for clicks: both panels and the gap strip between them. A point beside the inventory panel, in the gap's rows, is
     * outside, so a click there does not drop the held stack.
     *
     * @param x the point, relative to the menu's top left corner
     * @param y the point, relative to the menu's top left corner
     * @return whether the point is on the screen's outline
     */
    public static boolean contains(CofferTier tier, double x, double y) {
        return gridPanel(tier).contains(x, y) || gapStrip(tier).contains(x, y) || inventoryPanel(tier).contains(x, y);
    }

    /**
     * @return the x of the frame of the coffer slot in the given column.
     */
    public static int containerFrameX(int column) {
        return PADDING + column * SLOT_SIZE;
    }

    /**
     * @return the y of the frame of the coffer slot in the given row.
     */
    public static int containerFrameY(int row) {
        return GRID_Y + row * SLOT_SIZE;
    }

    /**
     * @return the x of the item of the coffer slot in the given column, which is what the slot's position is.
     */
    public static int containerX(int column) {
        return containerFrameX(column) + ITEM_OFFSET;
    }

    /**
     * @return the y of the item of the coffer slot in the given row, which is what the slot's position is.
     */
    public static int containerY(int row) {
        return containerFrameY(row) + ITEM_OFFSET;
    }

    /**
     * @return the x of the player inventory's first column of items.
     */
    public static int playerX(CofferTier tier) {
        return inventoryPanel(tier).x() + PLAYER_PADDING + ITEM_OFFSET;
    }

    /**
     * @return the y of the player inventory's first row of items.
     */
    public static int playerY(CofferTier tier) {
        return inventoryPanel(tier).y() + PLAYER_PADDING + ITEM_OFFSET;
    }

    /**
     * @return the y of the hotbar's items, below the player inventory after the hotbar gap.
     */
    public static int hotbarY(CofferTier tier) {
        return playerY(tier) + PLAYER_ROWS * SLOT_SIZE + HOTBAR_GAP;
    }
}
