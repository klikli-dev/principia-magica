// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.coffer;

/**
 * The geometry of the coffer menu, in screen pixels relative to the menu's top left corner. The menu and the screen both use it, so the slots
 * sit on their frames.
 * <p>
 * The coffer's slots are a grid of {@link CofferTier#columns()} by {@link CofferTier#rows()} under the name cartouche. The player inventory is
 * centred below them. The widest tier is 250 pixels wide and 232 tall, so it fits a 427x240 scaled screen.
 */
public final class CofferLayout {

    public static final int SLOT_SIZE = 18;
    public static final int MARGIN = 8;
    public static final int CARTOUCHE_Y = 6;
    public static final int CARTOUCHE_HEIGHT = 17;
    public static final int SLOTS_Y = 28;
    public static final int GAP = 12;
    public static final int PLAYER_COLUMNS = 9;
    public static final int PLAYER_ROWS = 3;

    private CofferLayout() {
    }

    /**
     * @return the width of the menu, which fits the coffer's columns with a margin on each side.
     */
    public static int width(CofferTier tier) {
        return 2 * MARGIN + SLOT_SIZE * tier.columns();
    }

    /**
     * @return the height of the menu, which ends below the player's hotbar.
     */
    public static int height(CofferTier tier) {
        return hotbarY(tier) + SLOT_SIZE + MARGIN;
    }

    /**
     * @return the x of the coffer slot in the given column, relative to the menu.
     */
    public static int containerX(int column) {
        return MARGIN + column * SLOT_SIZE;
    }

    /**
     * @return the y of the coffer slot in the given row, relative to the menu.
     */
    public static int containerY(int row) {
        return SLOTS_Y + row * SLOT_SIZE;
    }

    /**
     * @return the x of the player inventory's first column, centred in the menu.
     */
    public static int playerX(CofferTier tier) {
        return (width(tier) - PLAYER_COLUMNS * SLOT_SIZE) / 2;
    }

    /**
     * @return the y of the player inventory's first row, below the coffer's slots.
     */
    public static int playerY(CofferTier tier) {
        return SLOTS_Y + tier.rows() * SLOT_SIZE + GAP;
    }

    /**
     * @return the y of the hotbar, below the player inventory.
     */
    public static int hotbarY(CofferTier tier) {
        return playerY(tier) + PLAYER_ROWS * SLOT_SIZE + 4;
    }
}
