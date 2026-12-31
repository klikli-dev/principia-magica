// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveStructure;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveStructure.Cell;
import com.klikli_dev.principiamagica.content.golem.workshop.archive.ArchiveStructure.Rect;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.HashMap;
import java.util.Map;

/**
 * The detection table of the pure archive wall rules: sizes, holes, indexes, too large, mixed facings, touching walls, growing and shrinking.
 */
public final class ArchiveStructureGameTests {

    private ArchiveStructureGameTests() {
    }

    private record Point(int x, int y) {
    }

    private static ArchiveStructure.Grid grid(Map<Point, Cell> cells) {
        return (x, y) -> cells.getOrDefault(new Point(x, y), Cell.EMPTY);
    }

    private static Map<Point, Cell> rectangle(int width, int height, int indexX, int indexY, Cell... overrides) {
        Map<Point, Cell> cells = new HashMap<>();
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                cells.put(new Point(x, y), x == indexX && y == indexY ? Cell.INDEX : Cell.SLATE);
            }
        }
        return cells;
    }

    public static void validSizesAndTooSmall(GameTestHelper helper) {
        helper.assertTrue(ArchiveStructure.check(grid(rectangle(2, 2, 0, 0)), new Rect(0, 0, 2, 2)) == ArchiveStructure.Reason.NONE,
                "A filled 2x2 with one index forms");
        helper.assertTrue(ArchiveStructure.check(grid(rectangle(3, 2, 1, 1)), new Rect(0, 0, 3, 2)) == ArchiveStructure.Reason.NONE,
                "A filled 3x2 forms");
        helper.assertTrue(ArchiveStructure.check(grid(rectangle(5, 4, 4, 3)), new Rect(0, 0, 5, 4)) == ArchiveStructure.Reason.NONE,
                "A filled 5x4 forms");
        helper.assertTrue(ArchiveStructure.check(grid(rectangle(1, 2, 0, 0)), new Rect(0, 0, 1, 2)) == ArchiveStructure.Reason.NEEDS_RECTANGLE,
                "One wide is too small");
        helper.assertTrue(ArchiveStructure.check(grid(rectangle(2, 1, 0, 0)), new Rect(0, 0, 2, 1)) == ArchiveStructure.Reason.NEEDS_RECTANGLE,
                "One high is too small");
        helper.succeed();
    }

    public static void holesAndMixedFacingAreNotFilledRectangles(GameTestHelper helper) {
        Map<Point, Cell> hole = rectangle(3, 3, 0, 0);
        hole.remove(new Point(1, 1));
        helper.assertTrue(ArchiveStructure.check(grid(hole), new Rect(0, 0, 3, 3)) == ArchiveStructure.Reason.NEEDS_RECTANGLE,
                "A hole needs a filled rectangle");
        Map<Point, Cell> mixed = rectangle(3, 2, 0, 0);
        mixed.put(new Point(1, 1), Cell.EMPTY);
        helper.assertTrue(ArchiveStructure.check(grid(mixed), new Rect(0, 0, 3, 2)) == ArchiveStructure.Reason.NEEDS_RECTANGLE,
                "A mixed-facing block is a hole");
        helper.assertTrue(ArchiveStructure.reason(grid(mixed), 0, 0) == ArchiveStructure.Reason.NEEDS_RECTANGLE,
                "The unformed reason of a mixed-facing group needs a rectangle");
        helper.succeed();
    }

    public static void indexesMustBeExactlyOne(GameTestHelper helper) {
        Map<Point, Cell> two = rectangle(2, 2, 0, 0);
        two.put(new Point(1, 1), Cell.INDEX);
        helper.assertTrue(ArchiveStructure.check(grid(two), new Rect(0, 0, 2, 2)) == ArchiveStructure.Reason.ONLY_ONE_INDEX,
                "Two indexes are refused");
        Map<Point, Cell> none = rectangle(2, 2, 0, 0);
        none.put(new Point(0, 0), Cell.SLATE);
        helper.assertTrue(ArchiveStructure.check(grid(none), new Rect(0, 0, 2, 2)) == ArchiveStructure.Reason.ONLY_ONE_INDEX,
                "No index is refused");
        helper.assertTrue(ArchiveStructure.reason(grid(two), 0, 0) == ArchiveStructure.Reason.ONLY_ONE_INDEX,
                "The unformed reason of two indexes is only one index");
        helper.succeed();
    }

    public static void tooLargeIsRefused(GameTestHelper helper) {
        helper.assertTrue(ArchiveStructure.check(grid(rectangle(6, 2, 0, 0)), new Rect(0, 0, 6, 2)) == ArchiveStructure.Reason.TOO_LARGE,
                "Six wide is too large");
        helper.assertTrue(ArchiveStructure.check(grid(rectangle(2, 5, 0, 0)), new Rect(0, 0, 2, 5)) == ArchiveStructure.Reason.TOO_LARGE,
                "Five high is too large");
        Map<Point, Cell> big = rectangle(6, 2, 0, 0);
        helper.assertTrue(ArchiveStructure.reason(grid(big), 0, 0) == ArchiveStructure.Reason.TOO_LARGE,
                "The unformed reason of a too large group is too large");
        helper.succeed();
    }

    public static void growthNeedsALargerFilledRectangleContainingTheCurrentOne(GameTestHelper helper) {
        Map<Point, Cell> partial = rectangle(2, 2, 0, 0);
        partial.put(new Point(2, 0), Cell.SLATE);
        helper.assertTrue(ArchiveStructure.grow(grid(partial), new Rect(0, 0, 2, 2), -4, -3, 6, 5).isEmpty(),
                "A 3x2 with a hole is not a growth");
        Map<Point, Cell> full = new HashMap<>(partial);
        full.put(new Point(0, 2), Cell.SLATE);
        full.put(new Point(1, 2), Cell.SLATE);
        full.put(new Point(2, 1), Cell.SLATE);
        full.put(new Point(2, 2), Cell.SLATE);
        full.put(new Point(3, 2), Cell.SLATE);
        full.put(new Point(3, 1), Cell.SLATE);
        full.put(new Point(3, 0), Cell.SLATE);
        Rect grown = ArchiveStructure.grow(grid(full), new Rect(0, 0, 2, 2), -4, -3, 6, 5).orElseThrow().rect().orElseThrow();
        helper.assertTrue(grown.equals(new Rect(0, 0, 4, 3)), "The largest larger filled rectangle containing the wall wins, got " + grown);
        helper.succeed();
    }

    public static void touchingAndBackToBackWallsAreSeparate(GameTestHelper helper) {
        // Two 2x2 walls side by side in the same plane: each grid sees the other as OTHER_WALL
        Map<Point, Cell> first = new HashMap<>();
        for (int y = 0; y < 2; y++) {
            for (int x = 0; x < 2; x++) {
                first.put(new Point(x, y), x == 0 && y == 0 ? Cell.INDEX : Cell.SLATE);
                first.put(new Point(x + 2, y), Cell.OTHER_WALL);
            }
        }
        helper.assertTrue(ArchiveStructure.check(grid(first), new Rect(0, 0, 2, 2)) == ArchiveStructure.Reason.NONE,
                "The first touching wall stays a 2x2 wall");
        helper.assertTrue(ArchiveStructure.grow(grid(first), new Rect(0, 0, 2, 2), -4, -3, 6, 5).isEmpty(),
                "A wall never takes the blocks of another wall");
        Map<Point, Cell> second = new HashMap<>();
        for (int y = 0; y < 2; y++) {
            for (int x = 0; x < 2; x++) {
                second.put(new Point(x, y), Cell.OTHER_WALL);
                second.put(new Point(x + 2, y), x + 2 == 3 && y == 0 ? Cell.INDEX : Cell.SLATE);
            }
        }
        helper.assertTrue(ArchiveStructure.check(grid(second), new Rect(2, 0, 2, 2)) == ArchiveStructure.Reason.NONE,
                "The second touching wall stays its own 2x2 wall");
        // Back-to-back walls live in different planes and facings; each grid is its own plane, so both 2x2 rectangles are valid separately
        helper.assertTrue(ArchiveStructure.check(grid(rectangle(2, 2, 1, 0)), new Rect(0, 0, 2, 2)) == ArchiveStructure.Reason.NONE
                        && ArchiveStructure.check(grid(rectangle(2, 2, 0, 1)), new Rect(0, 0, 2, 2)) == ArchiveStructure.Reason.NONE,
                "Back-to-back walls are detected in their own planes");
        helper.succeed();
    }

    public static void shrinkingRecomputesTheRemainingGroup(GameTestHelper helper) {
        Map<Point, Cell> leftAfterCornerLoss = rectangle(3, 2, 0, 0);
        leftAfterCornerLoss.remove(new Point(2, 1));
        helper.assertTrue(ArchiveStructure.reason(grid(leftAfterCornerLoss), 0, 0) == ArchiveStructure.Reason.NEEDS_RECTANGLE,
                "A 3x2 missing a corner is no longer a formed rectangle");
        helper.assertTrue(ArchiveStructure.formation(grid(leftAfterCornerLoss), 0, 0, 4, 3).orElseThrow().rect().orElseThrow()
                        .equals(new Rect(0, 0, 2, 2)),
                "The remaining wall recomputes to the largest valid rectangle it still holds");
        helper.succeed();
    }

    public static void missingCellsSuggestTheNextRectangle(GameTestHelper helper) {
        Map<Point, Cell> single = Map.of(new Point(0, 0), Cell.SLATE);
        var missing = ArchiveStructure.missing(grid(single), 0, 0);
        helper.assertTrue(missing.size() == 3, "A single slate suggests the other three cells of a 2x2, got " + missing);
        Map<Point, Cell> three = rectangle(2, 2, 0, 0);
        three.remove(new Point(1, 1));
        three.put(new Point(0, 0), Cell.SLATE);
        var fourth = ArchiveStructure.missing(grid(three), 0, 0);
        helper.assertTrue(fourth.size() == 1 && fourth.getFirst().x() == 1 && fourth.getFirst().y() == 1,
                "A 2x2 with one hole suggests that hole, got " + fourth);
        helper.succeed();
    }
}
