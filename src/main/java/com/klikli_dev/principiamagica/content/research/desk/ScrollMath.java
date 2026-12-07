// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk;

/**
 * The scroll math of the Scribe's Desk lists: the length of a thumb, where it sits on its track, the offset a thumb position or a drag gives,
 * and what a click on the track does. It is pure integer math, so GameTests check it directly. {@code DeskScrollArea} applies it to the screen.
 * <p>
 * The units are pixels along the scroll axis. {@code track} is the length of the bar, {@code viewport} the visible part of the list, {@code length}
 * the whole list, and {@code max} the largest offset, which is {@code length - viewport}.
 */
public final class ScrollMath {

    /**
     * The smallest thumb a bar shows, so it stays grabbable on a long list.
     */
    public static final int MIN_THUMB = 6;

    private ScrollMath() {
    }

    /**
     * @return the length of the thumb: the viewport's share of the track, never below {@link #MIN_THUMB}. A list that fits fills the track.
     */
    public static int thumbLength(int track, int viewport, int length) {
        if (track <= 0) {
            return 0;
        }
        if (length <= viewport) {
            return track;
        }
        int share = (int) ((long) track * viewport / length);
        return Math.min(track, Math.max(MIN_THUMB, share));
    }

    /**
     * @return the start of the thumb along the track for an offset. The top of the list is the top of the track, the end is the end.
     */
    public static int thumbStart(int track, int thumb, int offset, int max) {
        int travel = track - thumb;
        if (max <= 0 || travel <= 0) {
            return 0;
        }
        int clamped = Math.clamp(offset, 0, max);
        return (int) ((long) travel * clamped / max);
    }

    /**
     * The inverse of {@link #thumbStart}: the offset that puts the thumb at a start along the track, rounded to the nearest offset.
     */
    public static int offsetAtThumbStart(int track, int thumb, int thumbStart, int max) {
        int travel = track - thumb;
        if (max <= 0 || travel <= 0) {
            return 0;
        }
        long start = Math.clamp(thumbStart, 0, travel);
        return Math.clamp((start * max + travel / 2) / travel, 0, max);
    }

    /**
     * The offset while the thumb is dragged. The thumb follows the mouse, so the offset moves by the mouse distance times the ratio of the
     * list to the travel of the thumb, the same as the golem's scroll list.
     *
     * @param startOffset the offset when the drag began.
     * @param startAlong  the mouse position along the track when the drag began.
     * @param along       the mouse position along the track now.
     */
    public static int dragOffset(int startOffset, int startAlong, int along, int track, int thumb, int max) {
        int travel = track - thumb;
        if (max <= 0 || travel <= 0) {
            return 0;
        }
        long next = startOffset + Math.round((double) (along - startAlong) * max / travel);
        return Math.clamp(next, 0, max);
    }

    /**
     * The offset after a click on the track beside the thumb: one viewport in the direction of the click, stopping at the ends.
     *
     * @param direction -1 for a click before the thumb, 1 for a click after it.
     */
    public static int pageOffset(int offset, int viewport, int max, int direction) {
        return Math.clamp((long) offset + (long) Integer.signum(direction) * viewport, 0, Math.max(0, max));
    }

    /**
     * Where a point along the track lies against the thumb.
     *
     * @return -1 before the thumb, 0 on the thumb, 1 after it.
     */
    public static int trackRegion(int along, int thumbStart, int thumb) {
        if (along < thumbStart) {
            return -1;
        }
        if (along < thumbStart + thumb) {
            return 0;
        }
        return 1;
    }
}
