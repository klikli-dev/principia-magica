// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.gauge;

/**
 * Plain-number layout constants for the compact Principle Gauge chain picker dialog.
 * Kept free of client classes so layout math stays shared and testable.
 */
public final class PrincipleGaugeLayout {

    public static final int PANEL_WIDTH = 184;
    public static final int PANEL_HEIGHT = 159;
    public static final int WIDTH = PANEL_WIDTH;
    public static final int HEIGHT = PANEL_HEIGHT;

    public static final int MARGIN_X = 12;
    public static final int MARGIN_Y = 9;
    public static final int CONTENT_X = 12;
    public static final int CONTENT_WIDTH = 160;

    /**
     * Title cartouche grown 2px downward (16 -> 18) so the title text sits 1px lower and stays vertically centered.
     */
    public static final int TITLE_X = 12;
    public static final int TITLE_Y = 9;
    public static final int TITLE_WIDTH = 160;
    public static final int TITLE_HEIGHT = 18;

    public static final int CHAIN_X = 12;
    public static final int CHAIN_Y = 31;
    public static final int CHAIN_WIDTH = 119;
    public static final int CHAIN_HEIGHT = 19;

    public static final int CHAIN_FULL_MAX = 6;
    public static final int CHAIN_FULL_STEP = 19;
    public static final int CHAIN_HALF_SIZE = 9;
    public static final int CHAIN_HALF_STEP = 10;
    public static final int CHAIN_HALF_PER_ROW = 12;
    public static final int CHAIN_HALF_SINGLE_ROW_OFFSET_Y = 5;

    public static final int CLEAR_BUTTON_X = 136;
    public static final int CLEAR_BUTTON_Y = 31;
    public static final int CLEAR_BUTTON_WIDTH = 36;
    public static final int CLEAR_BUTTON_HEIGHT = 18;

    public static final int STATUS_LINE_Y = 52;

    public static final int SEARCH_X = 12;
    public static final int SEARCH_Y = 64;
    public static final int SEARCH_WIDTH = 160;
    public static final int SEARCH_HEIGHT = 14;

    public static final int INSET_X = 12;
    public static final int INSET_Y = 82;
    public static final int INSET_WIDTH = 160;
    public static final int INSET_HEIGHT = 68;
    public static final int INSET_PAD_X = 11;
    public static final int INSET_PAD_X_SCROLL = 6;
    public static final int INSET_PAD_Y = 5;

    public static final int COLUMNS = 7;
    public static final int CELL_SIZE = 18;
    public static final int CELL_STEP = 20;

    public static final int SCROLLBAR_WIDTH = 6;
    public static final int SCROLLBAR_RIGHT_PAD = 2;
    public static final int SCROLL_STEP = 14;

    /**
     * Screen-relative geometry of one link slot inside the chain strip.
     */
    public record ChainSlot(int x, int y, int size, boolean halfScale) {
    }

    /**
     * Computes the position and size of the link slot at {@code index} for a chain of length {@code count}.
     * Up to 6 links draw at full 18x18 size; 7..12 scale to half size (9x9) in one centered row;
     * 13..24 scale to half size in two rows of 12.
     */
    public static ChainSlot chainSlot(int index, int count) {
        if (count <= CHAIN_FULL_MAX) {
            return new ChainSlot(CHAIN_X + index * CHAIN_FULL_STEP, CHAIN_Y, CELL_SIZE, false);
        }
        int col = index % CHAIN_HALF_PER_ROW;
        int row = index / CHAIN_HALF_PER_ROW;
        int startY = count <= CHAIN_HALF_PER_ROW ? CHAIN_Y + CHAIN_HALF_SINGLE_ROW_OFFSET_Y : CHAIN_Y;
        return new ChainSlot(CHAIN_X + col * CHAIN_HALF_STEP, startY + row * CHAIN_HALF_STEP, CHAIN_HALF_SIZE, true);
    }

    private PrincipleGaugeLayout() {
    }
}
