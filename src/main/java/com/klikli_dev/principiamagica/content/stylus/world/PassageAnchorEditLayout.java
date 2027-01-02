// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.world;

import net.minecraft.world.item.DyeColor;

import java.util.List;

/**
 * Pure, client-independent layout geometry for the Travel Anchor edit screen.
 * Keeps every element inside the {@code panel} nine-slice frame with balanced padding and zero overlaps.
 */
public final class PassageAnchorEditLayout {

    public record Box(int x, int y, int width, int height) {
        public int right() {
            return this.x + this.width;
        }

        public int bottom() {
            return this.y + this.height;
        }

        public boolean contains(double px, double py) {
            return px >= this.x && px < this.right() && py >= this.y && py < this.bottom();
        }

        public boolean contains(Box other) {
            return other.x >= this.x && other.y >= this.y
                    && other.right() <= this.right() && other.bottom() <= this.bottom();
        }

        public boolean overlaps(Box other) {
            return other.x < this.right() && this.x < other.right()
                    && other.y < this.bottom() && this.y < other.bottom();
        }
    }

    /**
     * Nine-slice border of the {@code panel} sprite (see {@code panel.png.mcmeta}).
     */
    public static final int PANEL_BORDER = 8;
    public static final int INNER_PADDING = 4;
    public static final int SIDE = PANEL_BORDER + INNER_PADDING;
    public static final int VERTICAL_GAP = 5;
    public static final int INSET_PAD = 4;

    public static final int PANEL_WIDTH = 224;
    public static final int INNER_WIDTH = PANEL_WIDTH - 2 * SIDE;

    public static final int TITLE_Y = PANEL_BORDER + 4;
    public static final int TITLE_HEIGHT = 16;
    public static final int TITLE_TEXT_PADDING = 6;

    public static final int NAME_Y = TITLE_Y + TITLE_HEIGHT + VERTICAL_GAP;
    public static final int NAME_HEIGHT = 14;

    public static final int PREVIEW_Y = NAME_Y + NAME_HEIGHT + VERTICAL_GAP;
    public static final int PREVIEW_HEIGHT = 24;
    public static final int PREVIEW_BADGE_SIZE = 18;
    public static final int ICON_SIZE = 16;

    public static final int GRID_COLS = 8;
    public static final int GRID_ROWS = 3;
    public static final int CELL_SIZE = 20;
    public static final int GRID_WIDTH = GRID_COLS * CELL_SIZE;
    public static final int GRID_HEIGHT = GRID_ROWS * CELL_SIZE;
    public static final int GRID_INSET_Y = PREVIEW_Y + PREVIEW_HEIGHT + VERTICAL_GAP;
    public static final int GRID_INSET_HEIGHT = GRID_HEIGHT + 2 * INSET_PAD;
    public static final int GRID_X = SIDE + (INNER_WIDTH - GRID_WIDTH) / 2;
    public static final int GRID_Y = GRID_INSET_Y + INSET_PAD;

    public static final int COLOR_INSET_Y = GRID_INSET_Y + GRID_INSET_HEIGHT + VERTICAL_GAP;
    public static final int HEX_Y = COLOR_INSET_Y + INSET_PAD;
    public static final int HEX_HEIGHT = 14;
    public static final int HEX_WIDTH = 66;
    public static final int HEX_GAP = 4;
    public static final int SWATCH_PREVIEW_SIZE = 14;
    public static final int RESET_BUTTON_WIDTH = 56;
    public static final int RESET_BUTTON_HEIGHT = 14;

    public static final int DYE_COUNT = DyeColor.values().length;
    public static final int DYE_SWATCH_SIZE = 11;
    public static final int DYE_SWATCH_GAP = 1;
    public static final int DYE_ROW_WIDTH = DYE_COUNT * DYE_SWATCH_SIZE + (DYE_COUNT - 1) * DYE_SWATCH_GAP;
    public static final int DYE_ROW_X = SIDE + (INNER_WIDTH - DYE_ROW_WIDTH) / 2;
    public static final int DYE_ROW_Y = HEX_Y + HEX_HEIGHT + INSET_PAD;
    public static final int COLOR_INSET_HEIGHT = (DYE_ROW_Y + DYE_SWATCH_SIZE + INSET_PAD) - COLOR_INSET_Y;

    public static final int BUTTON_Y = COLOR_INSET_Y + COLOR_INSET_HEIGHT + 6;
    public static final int BUTTON_HEIGHT = 20;
    public static final int BUTTON_GAP = 16;
    public static final int BUTTON_WIDTH = (INNER_WIDTH - BUTTON_GAP) / 2;

    public static final int PANEL_HEIGHT = BUTTON_Y + BUTTON_HEIGHT + SIDE;

    private PassageAnchorEditLayout() {
    }

    public static Box panel() {
        return new Box(0, 0, PANEL_WIDTH, PANEL_HEIGHT);
    }

    public static Box innerArea() {
        return new Box(PANEL_BORDER, PANEL_BORDER, PANEL_WIDTH - 2 * PANEL_BORDER, PANEL_HEIGHT - 2 * PANEL_BORDER);
    }

    public static Box titleBand() {
        return new Box(SIDE, TITLE_Y, INNER_WIDTH, TITLE_HEIGHT);
    }

    public static Box nameField() {
        return new Box(SIDE, NAME_Y, INNER_WIDTH, NAME_HEIGHT);
    }

    public static Box previewInset() {
        return new Box(SIDE, PREVIEW_Y, INNER_WIDTH, PREVIEW_HEIGHT);
    }

    public static Box iconGridInset() {
        return new Box(SIDE, GRID_INSET_Y, INNER_WIDTH, GRID_INSET_HEIGHT);
    }

    public static Box iconGrid() {
        return new Box(GRID_X, GRID_Y, GRID_WIDTH, GRID_HEIGHT);
    }

    public static Box iconCell(int index) {
        int col = index % GRID_COLS;
        int row = index / GRID_COLS;
        return new Box(GRID_X + col * CELL_SIZE, GRID_Y + row * CELL_SIZE, CELL_SIZE, CELL_SIZE);
    }

    public static Box colorInset() {
        return new Box(SIDE, COLOR_INSET_Y, INNER_WIDTH, COLOR_INSET_HEIGHT);
    }

    public static Box hexField() {
        return new Box(SIDE + INSET_PAD, HEX_Y, HEX_WIDTH, HEX_HEIGHT);
    }

    public static Box colorPreviewSwatch() {
        return new Box(SIDE + INSET_PAD + HEX_WIDTH + HEX_GAP, HEX_Y, SWATCH_PREVIEW_SIZE, SWATCH_PREVIEW_SIZE);
    }

    public static Box resetColorButton() {
        return new Box(SIDE + INNER_WIDTH - INSET_PAD - RESET_BUTTON_WIDTH, HEX_Y, RESET_BUTTON_WIDTH, RESET_BUTTON_HEIGHT);
    }

    public static Box dyeSwatch(int index) {
        return new Box(DYE_ROW_X + index * (DYE_SWATCH_SIZE + DYE_SWATCH_GAP), DYE_ROW_Y,
                DYE_SWATCH_SIZE, DYE_SWATCH_SIZE);
    }

    public static Box doneButton() {
        return new Box(SIDE, BUTTON_Y, BUTTON_WIDTH, BUTTON_HEIGHT);
    }

    public static Box cancelButton() {
        return new Box(SIDE + INNER_WIDTH - BUTTON_WIDTH, BUTTON_Y, BUTTON_WIDTH, BUTTON_HEIGHT);
    }

    /**
     * Top-level non-overlapping sections of the edit panel.
     */
    public static List<Box> sections() {
        return List.of(titleBand(), nameField(), previewInset(), iconGridInset(), colorInset(), doneButton(), cancelButton());
    }

    /**
     * Top-level non-overlapping controls inside the colour inset.
     */
    public static List<Box> colorControls() {
        return List.of(hexField(), colorPreviewSwatch(), resetColorButton());
    }
}
