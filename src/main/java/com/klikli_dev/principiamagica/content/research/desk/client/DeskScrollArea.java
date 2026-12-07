// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk.client;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout.Rect;
import com.klikli_dev.principiamagica.content.research.desk.ScrollMath;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/**
 * A list of the Scribe's Desk that can overflow. Its items are laid out at a fixed pitch, shifted by {@link #offset()}, and everything it
 * draws is clipped to its rectangle.
 * <p>
 * Every list scrolls the same way, as the golem's scroll list does: the mouse wheel scrolls it, and its scrollbar can be dragged by the thumb.
 * A click on the track beside the thumb pages the list by one viewport towards the click. The thumb is drawn in the bar's lane, 2 pixels thick,
 * and lights up while the mouse is over it or it is dragged. The arithmetic is in {@link ScrollMath}.
 * <p>
 * Rectangles are relative to the screen, the same as the layout, and the screen draws in its translated pose, so the clip uses them as they
 * are.
 */
final class DeskScrollArea {

    private static final int BAR_TRACK = 0x66000000;
    private static final int HANDLE_ACTIVE = 0xFFE0A030;

    private final Rect area;
    private final boolean horizontal;
    private final int pitch;
    private final Rect lane;
    private int length;
    private int offset;
    private boolean dragging;
    private int dragStartAlong;
    private int dragStartOffset;

    /**
     * @param area       the rectangle the list is shown in, and clipped to
     * @param horizontal true for a list that scrolls sideways, false for one that scrolls down
     * @param pitch      the distance between two items, the amount one wheel notch scrolls
     * @param lane       the lane of the scrollbar, 2 pixels thick: the bottom of a horizontal list, see {@link ScribesDeskLayout#verticalBar} for a
     *                   vertical one
     */
    DeskScrollArea(Rect area, boolean horizontal, int pitch, Rect lane) {
        this.area = area;
        this.horizontal = horizontal;
        this.pitch = pitch;
        this.lane = lane;
    }

    Rect area() {
        return this.area;
    }

    int pitch() {
        return this.pitch;
    }

    /**
     * @param length the length of the whole list along its scroll axis, in pixels.
     */
    void length(int length) {
        this.length = Math.max(0, length);
        this.offset = this.clamp(this.offset);
    }

    int offset() {
        return this.offset;
    }

    /**
     * @return the largest offset, 0 if the list fits.
     */
    int max() {
        return Math.max(0, this.length - this.viewport());
    }

    boolean overflows() {
        return this.max() > 0;
    }

    void scrollToEnd() {
        this.offset = this.max();
    }

    void scrollToStart() {
        this.offset = 0;
    }

    /**
     * Scrolls the least amount that shows the item, see {@link ScribesDeskLayout#revealOffset}.
     *
     * @param start the start of the item along the list, the same units as {@link #pitch()}.
     * @param size  the size of the item along the list.
     */
    void reveal(int start, int size) {
        this.offset = ScribesDeskLayout.revealOffset(this.offset, start, size, this.viewport(), this.length);
    }

    /**
     * Scrolls by the wheel amount. A positive amount scrolls up or left, as in vanilla lists.
     */
    void wheel(double amount) {
        int steps = (int) Math.signum(amount);
        this.offset = this.clamp(this.offset - steps * this.pitch);
    }

    /**
     * @return the position of item {@code index} along the scroll axis, relative to the area. May be outside the area.
     */
    int itemPosition(int index) {
        return index * this.pitch - this.offset;
    }

    /**
     * @return the index of the item under the point, or -1 if the point is outside the area.
     */
    int indexAt(double x, double y) {
        if (!this.contains(x, y)) {
            return -1;
        }
        double along = this.horizontal ? x - this.area.x() : y - this.area.y();
        return (int) ((along + this.offset) / this.pitch);
    }

    boolean contains(double x, double y) {
        return within(this.area, x, y);
    }

    /**
     * Starts clipping to the area. Everything drawn until {@link #unclip} is inside the area.
     */
    void clip(GuiGraphicsExtractor graphics) {
        graphics.enableScissor(this.area.x(), this.area.y(), this.area.right(), this.area.bottom());
    }

    void unclip(GuiGraphicsExtractor graphics) {
        graphics.disableScissor();
    }

    /**
     * Presses the mouse on the scrollbar lane. On the thumb, the thumb is grabbed for a drag. On the track beside it, the list pages one viewport
     * towards the click.
     *
     * @return true if the press was on the lane of a list that overflows, so the press is used up.
     */
    boolean press(double x, double y) {
        if (!this.overflows() || !within(this.lane, x, y)) {
            return false;
        }
        int along = this.alongLane(x, y);
        int region = ScrollMath.trackRegion(along, this.thumbStart(), this.thumbLength());
        if (region == 0) {
            this.dragging = true;
            this.dragStartAlong = along;
            this.dragStartOffset = this.offset;
        } else {
            this.offset = ScrollMath.pageOffset(this.offset, this.viewport(), this.max(), region);
        }
        return true;
    }

    /**
     * Moves the list while its thumb is dragged. Does nothing otherwise.
     */
    void drag(double x, double y) {
        if (!this.dragging) {
            return;
        }
        this.offset = ScrollMath.dragOffset(this.dragStartOffset, this.dragStartAlong, this.alongLane(x, y), this.trackLength(), this.thumbLength(),
                this.max());
    }

    void release() {
        this.dragging = false;
    }

    boolean dragging() {
        return this.dragging;
    }

    /**
     * Draws the scrollbar in its lane, if the list overflows. The thumb lights up while the mouse is over it or it is dragged.
     */
    void drawBar(GuiGraphicsExtractor graphics, double mouseX, double mouseY) {
        if (!this.overflows()) {
            return;
        }
        int start = this.thumbStart();
        int thumb = this.thumbLength();
        int handle = this.dragging || this.overThumb(mouseX, mouseY) ? HANDLE_ACTIVE : GuiStyles.TEXT_PRIMARY;
        graphics.fill(this.lane.x(), this.lane.y(), this.lane.right(), this.lane.bottom(), BAR_TRACK);
        if (this.horizontal) {
            graphics.fill(this.lane.x() + start, this.lane.y(), this.lane.x() + start + thumb, this.lane.bottom(), handle);
        } else {
            graphics.fill(this.lane.x(), this.lane.y() + start, this.lane.right(), this.lane.y() + start + thumb, handle);
        }
    }

    private boolean overThumb(double x, double y) {
        if (!within(this.lane, x, y)) {
            return false;
        }
        return ScrollMath.trackRegion(this.alongLane(x, y), this.thumbStart(), this.thumbLength()) == 0;
    }

    private int thumbLength() {
        return ScrollMath.thumbLength(this.trackLength(), this.viewport(), this.length);
    }

    private int thumbStart() {
        return ScrollMath.thumbStart(this.trackLength(), this.thumbLength(), this.offset, this.max());
    }

    private int trackLength() {
        return this.horizontal ? this.lane.width() : this.lane.height();
    }

    private int alongLane(double x, double y) {
        return (int) Math.floor(this.horizontal ? x - this.lane.x() : y - this.lane.y());
    }

    private int viewport() {
        return this.horizontal ? this.area.width() : this.area.height();
    }

    private int clamp(int value) {
        return Math.clamp(value, 0, this.max());
    }

    private static boolean within(Rect rect, double x, double y) {
        return x >= rect.x() && x < rect.right() && y >= rect.y() && y < rect.bottom();
    }
}
