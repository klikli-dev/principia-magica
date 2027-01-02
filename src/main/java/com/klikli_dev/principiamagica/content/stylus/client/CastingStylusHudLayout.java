// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

/**
 * Pure layout calculator for the Casting Stylus HUD.
 * Has no Minecraft or client dependencies so every anchor, resolution, clamping, and stability invariant can be
 * exercised directly by tests.
 */
public final class CastingStylusHudLayout {

    public static final int PANEL_WIDTH = 132;
    public static final int MERGED_PANEL_WIDTH = 192;
    public static final int HINTS_MAX_WIDTH = 196;
    public static final int MIN_PANEL_WIDTH = 48;
    public static final int PADDING = 3;
    public static final int EDGE_MARGIN = 4;
    public static final int PANEL_GAP = 4;
    public static final int LINE_HEIGHT = 9;
    public static final int ICON_SIZE = 16;
    public static final int BAR_GAP = 2;
    public static final int BAR_HEIGHT = 3;
    public static final int ROW_GAP = 4;
    public static final int BAR_ROW_HEIGHT = LINE_HEIGHT + BAR_GAP + BAR_HEIGHT;
    public static final int BAR_ROW_STRIDE = BAR_ROW_HEIGHT + ROW_GAP;
    public static final int LENS_ROW_HEIGHT = ICON_SIZE;
    public static final int MAIN_HEIGHT = 2 * PADDING + 2 * BAR_ROW_STRIDE + LENS_ROW_HEIGHT;

    public static final int MERGED_HINT_SLOTS = 3;
    public static final int MERGED_HINTS_HEIGHT = MERGED_HINT_SLOTS * LINE_HEIGHT;
    public static final int HINTS_DIVIDER_GAP = 5;
    public static final int MERGED_MAIN_HEIGHT = MAIN_HEIGHT + HINTS_DIVIDER_GAP + MERGED_HINTS_HEIGHT;

    public static final int HINTS_BACKGROUND_COLOR = 0x66000000;
    public static final int HINTS_DIVIDER_COLOR = 0x33FFFFFF;

    public static final Anchor DEFAULT_HINTS_ANCHOR = Anchor.BOTTOM_LEFT;
    public static final int DEFAULT_HINTS_Y = -16;
    /**
     * Height reserved from the bottom edge of the screen by vanilla's chat input box (12 px + 2 px bottom margin).
     */
    public static final int CHAT_INPUT_CLEARANCE = 14;

    public static final int SELECTOR_ROW_HEIGHT = 14;
    public static final int SELECTOR_VISIBLE_SLOTS = 3;
    public static final int SELECTOR_CONTENT_HEIGHT = SELECTOR_VISIBLE_SLOTS * SELECTOR_ROW_HEIGHT;
    public static final int SELECTOR_FULL_HEIGHT = 2 * PADDING + SELECTOR_CONTENT_HEIGHT;
    public static final int SELECTOR_GAP = 2;

    /**
     * Vanilla hotbar half-width (91) plus the offhand slot width (29) on either side of the screen center.
     * The hotbar attack indicator (up to 91 + 24 = 115) fits inside this same bound.
     */
    public static final int HOTBAR_HALF_EXTENT = 120;
    /**
     * Vanilla hotbar selection/offhand sprite height (23) from the bottom edge of the screen.
     */
    public static final int HOTBAR_HEIGHT = 23;
    /**
     * Visual gap kept above the hotbar when the panel sits above it.
     */
    public static final int HOTBAR_GAP = 4;
    public static final int HOTBAR_CLEARANCE = HOTBAR_HEIGHT + HOTBAR_GAP;

    /**
     * Vanilla status rows beside the hotbar (Gui, mojmap): hearts start at {@code guiWidth/2 - 91},
     * food and air end at {@code guiWidth/2 + 91}, on the base line {@code guiHeight - 39}. Icons are
     * 9 px wide on an 8 px stride, so ten of them span 81 px.
     */
    public static final int STATUS_HALF_EXTENT = 91;
    public static final int STATUS_ICON_SPAN = 81;
    public static final int HEART_BASE_OFFSET = 39;
    public static final int HEALTH_ROW_STRIDE = 10;
    /**
     * Heart rows (health plus absorption containers) reserved above the hotbar. Two rows cover a full
     * health bar plus a generous absorption supply, so panels keep a fixed position instead of jumping
     * when the armor row appears or absorption hearts push onto a second row.
     */
    public static final int RESERVED_HEALTH_ROWS = 2;
    public static final int ARMOR_ROW_STRIDE = 10;
    /**
     * Offset of the top of the reserved heart/armor block from the bottom edge of the screen.
     */
    public static final int LEFT_STATUS_TOP_OFFSET = HEART_BASE_OFFSET
            + (RESERVED_HEALTH_ROWS - 1) * HEALTH_ROW_STRIDE + ARMOR_ROW_STRIDE;
    /**
     * The right side reserves one extra row for air bubbles above a ridden mob's hearts (vanilla draws
     * plain air one row above food, which already fits inside {@link #LEFT_STATUS_TOP_OFFSET}).
     */
    public static final int RIGHT_STATUS_TOP_OFFSET = LEFT_STATUS_TOP_OFFSET + HEALTH_ROW_STRIDE;
    /**
     * Offset of the bottom of the heart/food row (its 9 px icons end 30 px above the screen bottom).
     */
    public static final int STATUS_BOTTOM_OFFSET = HEART_BASE_OFFSET - 9;
    /**
     * Visual gap kept between a panel and any vanilla bottom-row element it had to move away from.
     */
    public static final int VANILLA_GAP = 4;

    public enum Anchor {
        TOP_LEFT,
        TOP_CENTER,
        TOP_RIGHT,
        MIDDLE_LEFT,
        MIDDLE_RIGHT,
        BOTTOM_LEFT,
        BOTTOM_CENTER,
        BOTTOM_RIGHT;

        public boolean isTop() {
            return this == TOP_LEFT || this == TOP_CENTER || this == TOP_RIGHT;
        }

        public boolean isBottom() {
            return this == BOTTOM_LEFT || this == BOTTOM_CENTER || this == BOTTOM_RIGHT;
        }

        public boolean isLeft() {
            return this == TOP_LEFT || this == MIDDLE_LEFT || this == BOTTOM_LEFT;
        }

        public boolean isRight() {
            return this == TOP_RIGHT || this == MIDDLE_RIGHT || this == BOTTOM_RIGHT;
        }
    }

    public record Rect(int x, int y, int width, int height) {
        public static final Rect EMPTY = new Rect(0, 0, 0, 0);

        public int right() {
            return this.x + this.width;
        }

        public int bottom() {
            return this.y + this.height;
        }

        public boolean isEmpty() {
            return this.width <= 0 || this.height <= 0;
        }

        public boolean intersects(Rect other) {
            if (this.isEmpty() || other.isEmpty()) {
                return false;
            }
            return this.x < other.right() && this.right() > other.x
                    && this.y < other.bottom() && this.bottom() > other.y;
        }
    }

    public record Layout(
            Rect mainPanel,
            Rect selectorPanel,
            boolean selectorAbove,
            Rect hintsPanel,
            Rect mergedHintsArea,
            int solarTextY,
            int solarBarY,
            int lunarTextY,
            int lunarBarY,
            int lensRowY
    ) {
    }

    private CastingStylusHudLayout() {
    }

    /**
     * Returns the bounding box of the vanilla hotbar together with the offhand slot and attack indicator.
     */
    public static Rect hotbarBounds(int screenWidth, int screenHeight) {
        int centerX = screenWidth / 2;
        return new Rect(centerX - HOTBAR_HALF_EXTENT, screenHeight - HOTBAR_HEIGHT,
                2 * HOTBAR_HALF_EXTENT, HOTBAR_HEIGHT);
    }

    /**
     * Returns the reserved vanilla heart/armor/absorption block left of the screen center. The height is
     * fixed (see {@link #RESERVED_HEALTH_ROWS}) so panels never jump when armor or extra heart rows appear.
     */
    public static Rect leftStatusBounds(int screenWidth, int screenHeight) {
        int centerX = screenWidth / 2;
        return new Rect(centerX - STATUS_HALF_EXTENT, screenHeight - LEFT_STATUS_TOP_OFFSET,
                STATUS_ICON_SPAN, LEFT_STATUS_TOP_OFFSET - STATUS_BOTTOM_OFFSET);
    }

    /**
     * Returns the reserved vanilla food/air block right of the screen center (including vehicle hearts).
     */
    public static Rect rightStatusBounds(int screenWidth, int screenHeight) {
        int centerX = screenWidth / 2;
        return new Rect(centerX + STATUS_HALF_EXTENT - STATUS_ICON_SPAN, screenHeight - RIGHT_STATUS_TOP_OFFSET,
                STATUS_ICON_SPAN, RIGHT_STATUS_TOP_OFFSET - STATUS_BOTTOM_OFFSET);
    }

    /**
     * Returns the maximum width available for the separate action hints panel so opposite-side anchors stay
     * horizontally clear of the main panel even on narrow scaled resolutions. Bottom-anchored hints are
     * additionally wrapped to the free width beside the vanilla heart/food rows (starting at the panel's
     * user-offset position), so they sit left of the hearts or right of the food instead of covering them;
     * when that free width is too small the caller keeps a wider panel and placement lifts it above the
     * reserved status rows. A bottom edge the user already moved above the reserved rows needs no wrapping.
     */
    public static int separateHintsMaxWidth(int screenWidth, int screenHeight,
                                            Anchor mainAnchor, int mainOffsetX, int mainOffsetY,
                                            Anchor hintsAnchor, int hintsOffsetX, int hintsOffsetY) {
        int available = Math.max(MIN_PANEL_WIDTH, screenWidth - 2 * EDGE_MARGIN);
        int mainWidth = clampPanelWidth(screenWidth, PANEL_WIDTH);
        Rect mainPanel = placePanel(screenWidth, screenHeight, mainWidth, MAIN_HEIGHT,
                mainAnchor, mainOffsetX, mainOffsetY);
        if (hintsAnchor.isLeft() && mainAnchor.isRight()) {
            int spaceLeft = mainPanel.x() - PANEL_GAP - EDGE_MARGIN;
            if (spaceLeft >= MIN_PANEL_WIDTH) {
                available = Math.min(available, spaceLeft);
            }
        } else if (hintsAnchor.isRight() && mainAnchor.isLeft()) {
            int spaceRight = (screenWidth - EDGE_MARGIN) - (mainPanel.right() + PANEL_GAP);
            if (spaceRight >= MIN_PANEL_WIDTH) {
                available = Math.min(available, spaceRight);
            }
        }
        if (hintsAnchor.isBottom() && (hintsAnchor.isLeft() || hintsAnchor.isRight())) {
            int topOffset = hintsAnchor.isLeft() ? LEFT_STATUS_TOP_OFFSET : RIGHT_STATUS_TOP_OFFSET;
            int placedBottom = clampCoord(screenHeight - EDGE_MARGIN + hintsOffsetY,
                    EDGE_MARGIN + MIN_PANEL_WIDTH, screenHeight - EDGE_MARGIN);
            if (placedBottom > screenHeight - topOffset - VANILLA_GAP) {
                int free;
                if (hintsAnchor.isLeft()) {
                    int placedLeft = clampCoord(EDGE_MARGIN + hintsOffsetX, EDGE_MARGIN,
                            screenWidth - EDGE_MARGIN - MIN_PANEL_WIDTH);
                    free = leftStatusBounds(screenWidth, screenHeight).x() - VANILLA_GAP - placedLeft;
                } else {
                    Rect status = rightStatusBounds(screenWidth, screenHeight);
                    int placedRight = clampCoord(screenWidth - EDGE_MARGIN + hintsOffsetX,
                            EDGE_MARGIN + MIN_PANEL_WIDTH, screenWidth - EDGE_MARGIN);
                    free = placedRight - VANILLA_GAP - status.right();
                }
                if (free >= MIN_PANEL_WIDTH) {
                    available = Math.min(available, free);
                }
            }
        }
        return Math.min(HINTS_MAX_WIDTH, available);
    }

    /**
     * Computes the main panel layout without action hints.
     */
    public static Layout compute(int screenWidth, int screenHeight, Anchor anchor,
                                 int offsetX, int offsetY, float selectorOpenFraction) {
        return compute(screenWidth, screenHeight, anchor, offsetX, offsetY, selectorOpenFraction,
                false, false, DEFAULT_HINTS_ANCHOR, 0, DEFAULT_HINTS_Y, 0, 0);
    }

    /**
     * Computes the fixed main panel rectangle, internal row positions, selector popup rectangle, and action hints
     * placement for both separate and merged modes.
     * <p>
     * The main panel and all row coordinates never depend on {@code selectorOpenFraction}. When {@code hintsMerged}
     * is true and {@code hintsEnabled} is true, the combined block reserves {@link #MERGED_HINTS_HEIGHT} directly
     * below the lens row so changing or temporarily hiding hint rows never moves the Ka bars or lens row.
     */
    public static Layout compute(int screenWidth, int screenHeight,
                                 Anchor mainAnchor, int mainOffsetX, int mainOffsetY,
                                 float selectorOpenFraction,
                                 boolean hintsEnabled, boolean hintsMerged,
                                 Anchor hintsAnchor, int hintsOffsetX, int hintsOffsetY,
                                 int hintsWidth, int hintsHeight) {
        boolean mergedActive = hintsEnabled && hintsMerged;
        int mainWidth = clampPanelWidth(screenWidth, mergedActive ? MERGED_PANEL_WIDTH : PANEL_WIDTH);
        int mainHeight = mergedActive ? MERGED_MAIN_HEIGHT : MAIN_HEIGHT;

        Rect mainPanel = placePanel(screenWidth, screenHeight, mainWidth, mainHeight,
                mainAnchor, mainOffsetX, mainOffsetY);

        int solarTextY = mainPanel.y() + PADDING;
        int solarBarY = solarTextY + LINE_HEIGHT + BAR_GAP;
        int lunarTextY = solarTextY + BAR_ROW_STRIDE;
        int lunarBarY = lunarTextY + LINE_HEIGHT + BAR_GAP;
        int lensRowY = lunarTextY + BAR_ROW_STRIDE;

        Rect selectorPanel = computeSelector(screenWidth, screenHeight, mainPanel, mainAnchor, selectorOpenFraction);
        boolean selectorAbove = isSelectorAbove(screenHeight, mainPanel, mainAnchor);

        Rect mergedHintsArea = Rect.EMPTY;
        Rect hintsPanel = Rect.EMPTY;
        if (mergedActive) {
            int areaY = lensRowY + LENS_ROW_HEIGHT + HINTS_DIVIDER_GAP;
            int areaWidth = Math.max(8, mainPanel.width() - 2 * PADDING);
            mergedHintsArea = new Rect(mainPanel.x() + PADDING, areaY, areaWidth, MERGED_HINTS_HEIGHT);
        } else if (hintsEnabled && hintsWidth > 0 && hintsHeight > 0) {
            int maxW = Math.max(1, screenWidth - 2 * EDGE_MARGIN);
            int maxH = Math.max(1, screenHeight - 2 * EDGE_MARGIN);
            Rect placed = placePanel(screenWidth, screenHeight,
                    Math.min(hintsWidth, maxW), Math.min(hintsHeight, maxH),
                    hintsAnchor, hintsOffsetX, hintsOffsetY);
            hintsPanel = avoidPanel(screenWidth, screenHeight, placed, mainPanel);
        }

        return new Layout(mainPanel, selectorPanel, selectorAbove, hintsPanel, mergedHintsArea,
                solarTextY, solarBarY, lunarTextY, lunarBarY, lensRowY);
    }

    private static Rect placePanel(int screenWidth, int screenHeight, int width, int height,
                                   Anchor anchor, int offsetX, int offsetY) {
        int baseX = anchorX(screenWidth, width, anchor);
        int baseY = anchorY(screenHeight, height, anchor);
        int x = clampCoord(baseX + offsetX, EDGE_MARGIN, screenWidth - EDGE_MARGIN - width);
        int y = clampCoord(baseY + offsetY, EDGE_MARGIN, screenHeight - EDGE_MARGIN - height);
        y = avoidVanillaBottomZones(screenWidth, screenHeight, x, y, width, height);
        return new Rect(x, y, width, height);
    }

    private static Rect avoidPanel(int screenWidth, int screenHeight, Rect hints, Rect obstacle) {
        if (!hints.intersects(obstacle)) {
            return hints;
        }
        int aboveY = obstacle.y() - PANEL_GAP - hints.height();
        if (aboveY >= EDGE_MARGIN) {
            int liftedY = avoidVanillaBottomZones(screenWidth, screenHeight, hints.x(), aboveY, hints.width(), hints.height());
            return new Rect(hints.x(), liftedY, hints.width(), hints.height());
        }
        int belowY = obstacle.bottom() + PANEL_GAP;
        if (belowY + hints.height() <= screenHeight - EDGE_MARGIN) {
            Rect below = new Rect(hints.x(), belowY, hints.width(), hints.height());
            if (!intersectsVanillaZones(screenWidth, screenHeight, below)) {
                return below;
            }
        }
        int clampedY = clampCoord(aboveY, EDGE_MARGIN, screenHeight - EDGE_MARGIN - hints.height());
        return new Rect(hints.x(), clampedY, hints.width(), hints.height());
    }

    private static boolean isSelectorAbove(int screenHeight, Rect mainPanel, Anchor anchor) {
        int spaceAbove = mainPanel.y() - SELECTOR_GAP - EDGE_MARGIN;
        int spaceBelow = screenHeight - EDGE_MARGIN - (mainPanel.bottom() + SELECTOR_GAP);
        if (anchor.isTop()) {
            return spaceBelow < SELECTOR_FULL_HEIGHT && spaceAbove > spaceBelow;
        }
        return spaceAbove >= SELECTOR_FULL_HEIGHT || spaceAbove >= spaceBelow;
    }

    private static Rect computeSelector(int screenWidth, int screenHeight, Rect mainPanel,
                                        Anchor anchor, float selectorOpenFraction) {
        float fraction = Math.clamp(selectorOpenFraction, 0.0F, 1.0F);
        int selectorWidth = mainPanel.width();
        int selectorX = mainPanel.x();
        boolean openAbove = isSelectorAbove(screenHeight, mainPanel, anchor);

        int selectorHeight = fraction <= 0.001F ? 0 : Math.round(SELECTOR_FULL_HEIGHT * fraction);
        int selectorY;
        if (openAbove) {
            int selectorBottom = mainPanel.y() - SELECTOR_GAP;
            selectorY = selectorBottom - selectorHeight;
            if (selectorY < EDGE_MARGIN) {
                selectorY = EDGE_MARGIN;
                selectorHeight = Math.max(0, Math.min(selectorHeight, selectorBottom - EDGE_MARGIN));
            }
        } else {
            selectorY = mainPanel.bottom() + SELECTOR_GAP;
            int maxBottom = screenHeight - EDGE_MARGIN;
            if (selectorY + selectorHeight > maxBottom) {
                selectorHeight = Math.max(0, maxBottom - selectorY);
            }
        }
        return new Rect(selectorX, selectorY, selectorWidth, selectorHeight);
    }

    private static int clampPanelWidth(int screenWidth, int desiredWidth) {
        int available = Math.max(1, screenWidth - 2 * EDGE_MARGIN);
        return Math.min(Math.max(MIN_PANEL_WIDTH, desiredWidth), available);
    }

    private static int anchorX(int screenWidth, int width, Anchor anchor) {
        if (anchor.isLeft()) {
            return EDGE_MARGIN;
        }
        if (anchor.isRight()) {
            return screenWidth - EDGE_MARGIN - width;
        }
        return (screenWidth - width) / 2;
    }

    private static int anchorY(int screenHeight, int height, Anchor anchor) {
        if (anchor.isTop()) {
            return EDGE_MARGIN;
        }
        if (anchor.isBottom()) {
            return screenHeight - EDGE_MARGIN - height;
        }
        return (screenHeight - height) / 2;
    }

    /**
     * Moves a panel up until it clears the hotbar/offhand slot and the reserved heart/food/air rows
     * (each inflated by {@link #VANILLA_GAP}). Panels beside those rows keep their user-set position;
     * only a panel that would actually cover a vanilla row is lifted above the rows it overlaps.
     */
    private static int avoidVanillaBottomZones(int screenWidth, int screenHeight, int x, int y, int width, int height) {
        Rect[] zones = {
                hotbarBounds(screenWidth, screenHeight),
                leftStatusBounds(screenWidth, screenHeight),
                rightStatusBounds(screenWidth, screenHeight)
        };
        for (int iteration = 0; iteration < zones.length; iteration++) {
            Rect rect = new Rect(x, y, width, height);
            int liftBottom = Integer.MAX_VALUE;
            for (Rect zone : zones) {
                if (rect.intersects(inflated(zone))) {
                    liftBottom = Math.min(liftBottom, zone.y() - VANILLA_GAP);
                }
            }
            if (liftBottom == Integer.MAX_VALUE) {
                return y;
            }
            int liftedY = Math.max(EDGE_MARGIN, liftBottom - height);
            if (liftedY == y) {
                return y;
            }
            y = liftedY;
        }
        return y;
    }

    private static boolean intersectsVanillaZones(int screenWidth, int screenHeight, Rect rect) {
        return rect.intersects(inflated(hotbarBounds(screenWidth, screenHeight)))
                || rect.intersects(inflated(leftStatusBounds(screenWidth, screenHeight)))
                || rect.intersects(inflated(rightStatusBounds(screenWidth, screenHeight)));
    }

    private static Rect inflated(Rect rect) {
        return new Rect(rect.x() - VANILLA_GAP, rect.y() - VANILLA_GAP,
                rect.width() + 2 * VANILLA_GAP, rect.height() + 2 * VANILLA_GAP);
    }

    private static int clampCoord(int value, int min, int max) {
        if (max < min) {
            return min;
        }
        return Math.clamp(value, min, max);
    }
}
