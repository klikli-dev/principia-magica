// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The pure rules of an archive wall's shape. A wall is a completely filled, one block deep vertical rectangle of same-facing archive blocks
 * with exactly one index block anywhere in it, at least {@link #MIN_WIDTH} by {@link #MIN_HEIGHT} and at most {@link #MAX_WIDTH} by
 * {@link #MAX_HEIGHT}.
 * <p>
 * The rules are side-neutral: coordinates are a local plane with x growing to the viewer's right and y growing up, and the class knows
 * nothing about levels, blocks or facings. Callers map their world to a {@link Grid}. A different-facing block or a block that is not
 * archive at a position is reported as {@link Cell#EMPTY}; a block belonging to another formed wall is reported as {@link Cell#OTHER_WALL},
 * so walls can touch, stand back to back and never take each other's blocks.
 */
public final class ArchiveStructure {

    /**
     * The smallest rectangle that forms a wall.
     */
    public static final int MIN_WIDTH = 2;
    public static final int MIN_HEIGHT = 2;
    /**
     * The largest rectangle that forms a wall.
     */
    public static final int MAX_WIDTH = 5;
    public static final int MAX_HEIGHT = 4;

    /**
     * What a grid cell holds, as far as one wall is concerned.
     */
    public enum Cell {
        /**
         * No archive block of the wall's facing is there, including an unloaded position or a block of another facing.
         */
        EMPTY,
        /**
         * An archive slate that is not yet part of another wall.
         */
        SLATE,
        /**
         * An archive index that is not yet part of another wall.
         */
        INDEX,
        /**
         * A block that belongs to another formed wall.
         */
        OTHER_WALL
    }

    /**
     * A grid of cells in the wall's local plane.
     */
    public interface Grid {
        Cell cell(int x, int y);
    }

    /**
     * A rectangle in the local plane. {@code minX} and {@code minY} are the bottom-left corner in grid coordinates; x grows right and y grows up.
     */
    public record Rect(int minX, int minY, int width, int height) {

        public Rect {
            if (width < 1 || height < 1) {
                throw new IllegalArgumentException("A rectangle has a positive width and height");
            }
        }

        public int maxX() {
            return this.minX + this.width - 1;
        }

        public int maxY() {
            return this.minY + this.height - 1;
        }

        public int area() {
            return this.width * this.height;
        }

        public boolean contains(int x, int y) {
            return x >= this.minX && x <= this.maxX() && y >= this.minY && y <= this.maxY();
        }

        public boolean contains(Rect other) {
            return other.minX >= this.minX && other.maxX() <= this.maxX() && other.minY >= this.minY && other.maxY() <= this.maxY();
        }

        /**
         * @return the cell at (x, y) as a coordinate inside this rectangle, one-based from the bottom-left (0..width-1, 0..height-1)
         */
        public int localX(int x) {
            return x - this.minX;
        }

        public int localY(int y) {
            return y - this.minY;
        }
    }

    /**
     * Why a rectangle or a group of archive blocks is not a wall.
     */
    public enum Reason {
        /**
         * The rectangle is a valid wall.
         */
        NONE,
        /**
         * It is not a completely filled rectangle of at least 2 by 2 same-facing archive blocks: a hole, a mixed facing, an unloaded
         * block, a block of another wall, or fewer than 2 by 2.
         */
        NEEDS_RECTANGLE,
        /**
         * It does not hold exactly one index block: none, or more than one.
         */
        ONLY_ONE_INDEX,
        /**
         * It is wider than 5 blocks or taller than 4 blocks.
         */
        TOO_LARGE
    }

    /**
     * The result of looking for a wall in a grid: the rectangle, its index position inside it (local to the rectangle's bottom-left),
     * and why no rectangle was found.
     */
    public record Fit(Reason reason, Optional<Rect> rect, int indexX, int indexY) {

        public boolean formed() {
            return this.rect.isPresent();
        }
    }

    private static final Comparator<Rect> BY_GROWTH = Comparator.comparingInt(Rect::area).reversed()
            .thenComparingInt(Rect::minX).thenComparingInt(Rect::minY).thenComparingInt(Rect::width).thenComparingInt(Rect::height);

    private ArchiveStructure() {
    }

    /**
     * Checks one rectangle against the rules. The dimensions are checked first, then that every cell is a slate or index, then that the
     * rectangle holds exactly one index.
     */
    public static Reason check(Grid grid, Rect rect) {
        if (rect.width() > MAX_WIDTH || rect.height() > MAX_HEIGHT) {
            return Reason.TOO_LARGE;
        }
        if (rect.width() < MIN_WIDTH || rect.height() < MIN_HEIGHT) {
            return Reason.NEEDS_RECTANGLE;
        }
        int indexes = 0;
        for (int y = rect.minY(); y <= rect.maxY(); y++) {
            for (int x = rect.minX(); x <= rect.maxX(); x++) {
                Cell cell = grid.cell(x, y);
                if (cell == null || cell == Cell.EMPTY || cell == Cell.OTHER_WALL) {
                    return Reason.NEEDS_RECTANGLE;
                }
                if (cell == Cell.INDEX) {
                    indexes++;
                }
            }
        }
        return indexes == 1 ? Reason.NONE : Reason.ONLY_ONE_INDEX;
    }

    /**
     * Checks one rectangle and, when it forms a wall, finds its index.
     */
    public static Fit fit(Grid grid, Rect rect) {
        Reason reason = check(grid, rect);
        if (reason != Reason.NONE) {
            return new Fit(reason, Optional.empty(), 0, 0);
        }
        for (int y = rect.minY(); y <= rect.maxY(); y++) {
            for (int x = rect.minX(); x <= rect.maxX(); x++) {
                if (grid.cell(x, y) == Cell.INDEX) {
                    return new Fit(Reason.NONE, Optional.of(rect), x - rect.minX(), y - rect.minY());
                }
            }
        }
        return new Fit(Reason.ONLY_ONE_INDEX, Optional.empty(), 0, 0);
    }

    /**
     * Finds the best valid wall rectangle within the inclusive area bounds. The largest area wins; ties are decided by the lower left
     * corner, then width and height, so the choice is deterministic.
     */
    public static Optional<Fit> formation(Grid grid, int minX, int minY, int maxX, int maxY) {
        Rect best = null;
        for (int width = MIN_WIDTH; width <= MAX_WIDTH; width++) {
            for (int height = MIN_HEIGHT; height <= MAX_HEIGHT; height++) {
                for (int x = minX; x + width - 1 <= maxX; x++) {
                    for (int y = minY; y + height - 1 <= maxY; y++) {
                        Rect candidate = new Rect(x, y, width, height);
                        if (best != null && BY_GROWTH.compare(candidate, best) >= 0) {
                            continue;
                        }
                        if (check(grid, candidate) == Reason.NONE) {
                            best = candidate;
                        }
                    }
                }
            }
        }
        return best == null ? Optional.empty() : Optional.of(fit(grid, best));
    }

    /**
     * Finds the best valid wall rectangle within the inclusive area bounds that contains the required point. Deterministic like
     * {@link #formation(Grid, int, int, int, int)}.
     */
    public static Optional<Fit> formationContaining(Grid grid, int minX, int minY, int maxX, int maxY, int requireX, int requireY) {
        Rect best = null;
        for (int width = MIN_WIDTH; width <= MAX_WIDTH; width++) {
            for (int height = MIN_HEIGHT; height <= MAX_HEIGHT; height++) {
                for (int x = minX; x + width - 1 <= maxX; x++) {
                    for (int y = minY; y + height - 1 <= maxY; y++) {
                        Rect candidate = new Rect(x, y, width, height);
                        if (!candidate.contains(requireX, requireY)) {
                            continue;
                        }
                        if (best != null && BY_GROWTH.compare(candidate, best) >= 0) {
                            continue;
                        }
                        if (check(grid, candidate) == Reason.NONE) {
                            best = candidate;
                        }
                    }
                }
            }
        }
        return best == null ? Optional.empty() : Optional.of(fit(grid, best));
    }

    /**
     * Finds the best valid wall rectangle containing the current one, within the inclusive area bounds. It is only a wall when it is
     * larger than the current rectangle, so attached blocks that do not complete a larger filled rectangle keep the wall as it is.
     */
    public static Optional<Fit> grow(Grid grid, Rect current, int minX, int minY, int maxX, int maxY) {
        Rect best = null;
        for (int width = MIN_WIDTH; width <= MAX_WIDTH; width++) {
            for (int height = MIN_HEIGHT; height <= MAX_HEIGHT; height++) {
                for (int x = minX; x + width - 1 <= maxX; x++) {
                    for (int y = minY; y + height - 1 <= maxY; y++) {
                        Rect candidate = new Rect(x, y, width, height);
                        if (candidate.area() <= current.area() || !candidate.contains(current)) {
                            continue;
                        }
                        if (best != null && BY_GROWTH.compare(candidate, best) >= 0) {
                            continue;
                        }
                        if (check(grid, candidate) == Reason.NONE) {
                            best = candidate;
                        }
                    }
                }
            }
        }
        return best == null ? Optional.empty() : Optional.of(fit(grid, best));
    }

    /**
     * The reason a group of unformed archive blocks is not a wall. The connected component of archive cells (slates and indexes, but not
     * other walls) that contains the seed is checked: its bounding rectangle is tested for size, holes (including mixed facings and
     * unloaded cells reported as empty) and the single index rule.
     */
    public static Reason reason(Grid grid, int seedX, int seedY) {
        Deque<int[]> open = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        open.add(new int[]{seedX, seedY});
        seen.add(key(seedX, seedY));
        int minX = seedX;
        int maxX = seedX;
        int minY = seedY;
        int maxY = seedY;
        int count = 0;
        while (!open.isEmpty()) {
            int[] point = open.poll();
            int x = point[0];
            int y = point[1];
            Cell cell = grid.cell(x, y);
            if (cell != Cell.SLATE && cell != Cell.INDEX) {
                continue;
            }
            count++;
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
            if (maxX - minX + 1 > MAX_WIDTH || maxY - minY + 1 > MAX_HEIGHT || count > MAX_WIDTH * MAX_HEIGHT + 8) {
                return Reason.TOO_LARGE;
            }
            int[][] steps = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
            for (int[] step : steps) {
                int nx = x + step[0];
                int ny = y + step[1];
                if (seen.add(key(nx, ny))) {
                    Cell next = grid.cell(nx, ny);
                    if (next == Cell.SLATE || next == Cell.INDEX) {
                        open.add(new int[]{nx, ny});
                    }
                }
            }
        }
        if (count == 0) {
            // The seed itself is no archive block (it may be a mixed facing or unloaded cell): no group can form
            return Reason.NEEDS_RECTANGLE;
        }
        Rect bounds = new Rect(minX, minY, maxX - minX + 1, maxY - minY + 1);
        return check(grid, bounds);
    }

    /**
     * Lists the missing cells of the smallest valid-sized rectangle around an unfinished group, for the building ghosts. The group is the
     * connected archive component of the seed, other walls excluded. When the group's bounds are smaller than 2 by 2, the bounds grow to
     * the right and up to 2 by 2; holes inside are included. Empty when the group is too large, holds more than one index, or already
     * fills its candidate rectangle (a missing index cannot be shown as a missing position of the same size).
     */
    public static List<Point> missing(Grid grid, int seedX, int seedY) {
        Deque<int[]> open = new ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        open.add(new int[]{seedX, seedY});
        seen.add(key(seedX, seedY));
        int minX = seedX;
        int maxX = seedX;
        int minY = seedY;
        int maxY = seedY;
        int count = 0;
        int indexes = 0;
        while (!open.isEmpty()) {
            int[] point = open.poll();
            int x = point[0];
            int y = point[1];
            Cell cell = grid.cell(x, y);
            if (cell != Cell.SLATE && cell != Cell.INDEX) {
                continue;
            }
            count++;
            if (cell == Cell.INDEX) {
                indexes++;
            }
            minX = Math.min(minX, x);
            maxX = Math.max(maxX, x);
            minY = Math.min(minY, y);
            maxY = Math.max(maxY, y);
            if (maxX - minX + 1 > MAX_WIDTH || maxY - minY + 1 > MAX_HEIGHT || indexes > 1 || count > MAX_WIDTH * MAX_HEIGHT) {
                return List.of();
            }
            for (int[] step : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                int nx = x + step[0];
                int ny = y + step[1];
                if (seen.add(key(nx, ny))) {
                    Cell next = grid.cell(nx, ny);
                    if (next == Cell.SLATE || next == Cell.INDEX) {
                        open.add(new int[]{nx, ny});
                    }
                }
            }
        }
        if (count == 0) {
            return List.of();
        }
        if (maxX - minX + 1 < MIN_WIDTH) {
            maxX = minX + MIN_WIDTH - 1;
        }
        if (maxY - minY + 1 < MIN_HEIGHT) {
            maxY = minY + MIN_HEIGHT - 1;
        }
        if (maxX - minX + 1 > MAX_WIDTH || maxY - minY + 1 > MAX_HEIGHT) {
            return List.of();
        }
        List<Point> missing = new ArrayList<>();
        for (int y = minY; y <= maxY; y++) {
            for (int x = minX; x <= maxX; x++) {
                Cell cell = grid.cell(x, y);
                if (cell != Cell.SLATE && cell != Cell.INDEX) {
                    missing.add(new Point(x, y));
                }
            }
        }
        return List.copyOf(missing);
    }

    /**
     * A grid coordinate.
     */
    public record Point(int x, int y) {
    }

    private static long key(int x, int y) {
        return ((long) x << 32) ^ (y & 0xFFFFFFFFL);
    }
}
