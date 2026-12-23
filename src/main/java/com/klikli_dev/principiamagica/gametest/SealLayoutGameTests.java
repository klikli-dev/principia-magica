// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.seal.client.SealLayout;
import com.klikli_dev.principiamagica.content.seal.client.SealLayout.Box;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;

/**
 * Checks the seal screen's layout numbers and the sprites it draws. The layout is pure numbers shared by the screen and the preview tool, so
 * these tests need no client. They check that every page sits inside the content area, that the parts of a page do not overlap, that every
 * box that holds parts keeps {@link SealLayout#PAD} pixels to its own edge, that the screen fits the golem GUI's limits, and that every sprite the
 * screen asks for is registered and has its texture file in the jar.
 */
public class SealLayoutGameTests {

    /**
     * The sprite names the seal screen and its pages draw, all of them through {@link GuiStyles#sprite(String)}.
     */
    private static final List<String> SPRITES = List.of("button", "button_hover", "button_disabled", "button_selected", "icon_seal_attributes",
            "icon_seal_contents", "icon_seal_items", "inset", "inventory_panel", "panel", "slot");

    /**
     * The panels of each page, in content coordinates. Every one must sit in the content area and must not overlap its siblings.
     */
    private static final Box TITLE = new Box(0, 0, SealLayout.TITLE_WIDTH, SealLayout.BUTTON_HEIGHT);
    private static final Box TAG_TITLE = new Box(0, 0, SealLayout.BACK_BUTTON.x() - SealLayout.PAD, SealLayout.BUTTON_HEIGHT);
    private static final Box ICON_TITLE = new Box(0, 0, SealLayout.UP_BUTTON.x() - SealLayout.PAD, SealLayout.BUTTON_HEIGHT);
    private static final List<Box> CONTENTS_PAGE = List.of(TITLE, SealLayout.SHOWCASE, SealLayout.CONTENTS_HINT);
    private static final List<Box> ITEMS_PAGE = List.of(TITLE, SealLayout.ITEMS_MODE, SealLayout.GRID_INSET, SealLayout.DETAIL);
    private static final List<Box> TAG_PAGE = List.of(TAG_TITLE, SealLayout.BACK_BUTTON, SealLayout.PAGE);
    private static final List<Box> ICON_PAGE = List.of(ICON_TITLE, SealLayout.UP_BUTTON, SealLayout.DOWN_BUTTON, SealLayout.BACK_BUTTON, SealLayout.PAGE);
    private static final List<Box> ATTRIBUTES_PAGE = List.of(TITLE, SealLayout.ATTRIBUTE_MODE, SealLayout.REFERENCE_PANEL,
            SealLayout.CANDIDATE_PANEL, SealLayout.RULE_PANEL);

    /**
     * The padding between the panel's inner edge and the content is the same on every side, and the content sits inside the panel's bevel.
     */
    public static void sealContentHasEqualPadding(GameTestHelper helper) {
        int left = SealLayout.CONTENT.x() - SealLayout.INNER_LEFT;
        int top = SealLayout.CONTENT.y() - SealLayout.INNER_TOP;
        int right = (SealLayout.PANEL_WIDTH - SealLayout.INNER_RIGHT) - SealLayout.CONTENT.right();
        int bottom = (SealLayout.PANEL_HEIGHT - SealLayout.INNER_BOTTOM) - SealLayout.CONTENT.bottom();
        helper.assertTrue(left == SealLayout.PAD && top == SealLayout.PAD && right == SealLayout.PAD && bottom == SealLayout.PAD,
                "The content should keep " + SealLayout.PAD + " pixels to the inner edge on every side, it has left " + left + ", top " + top
                        + ", right " + right + ", bottom " + bottom);
        helper.succeed();
    }

    /**
     * The screen fits the 427 by 240 limit, and the panel and the player's inventory panel sit inside the screen.
     */
    public static void sealScreenFitsTheGuiLimits(GameTestHelper helper) {
        helper.assertTrue(SealLayout.WIDTH <= 427 && SealLayout.HEIGHT <= 240,
                "The seal screen should fit 427 by 240, it is " + SealLayout.WIDTH + " by " + SealLayout.HEIGHT);
        Box screen = new Box(0, 0, SealLayout.WIDTH, SealLayout.HEIGHT);
        helper.assertTrue(screen.contains(new Box(SealLayout.PANEL_X, SealLayout.PANEL_Y, SealLayout.PANEL_WIDTH, SealLayout.PANEL_HEIGHT)),
                "The main panel should sit inside the screen");
        helper.assertTrue(screen.contains(new Box(SealLayout.INVENTORY_PANEL_X, SealLayout.INVENTORY_PANEL_Y,
                        SealLayout.INVENTORY_PANEL_WIDTH, SealLayout.INVENTORY_PANEL_HEIGHT)),
                "The inventory panel should sit inside the screen");
        helper.succeed();
    }

    /**
     * Every page's panels fit the content area, and no two of a page's panels overlap.
     */
    public static void sealPagesFitAndDoNotOverlap(GameTestHelper helper) {
        Box content = new Box(0, 0, SealLayout.CONTENT_WIDTH, SealLayout.CONTENT_HEIGHT);
        for (List<Box> page : List.of(CONTENTS_PAGE, ITEMS_PAGE, TAG_PAGE, ICON_PAGE, ATTRIBUTES_PAGE)) {
            for (int first = 0; first < page.size(); first++) {
                Box a = page.get(first);
                helper.assertTrue(content.contains(a), "A part should sit inside the content area: " + a);
                for (int second = first + 1; second < page.size(); second++) {
                    Box b = page.get(second);
                    helper.assertTrue(!a.overlaps(b), "Two parts of a page should not overlap: " + a + " and " + b);
                }
            }
        }
        helper.succeed();
    }

    /**
     * The title's text ends before the first button of its band, on every page that has buttons in the band.
     */
    public static void sealTitlesStopBeforeTheirButtons(GameTestHelper helper) {
        helper.assertTrue(TITLE.right() + SealLayout.PAD <= SealLayout.ITEMS_MODE.x(), "The items title should stop a pad before the Any or Exact toggle");
        helper.assertTrue(TITLE.right() + SealLayout.PAD <= SealLayout.ATTRIBUTE_MODE.x(), "The attributes title should stop a pad before the mode button");
        helper.assertTrue(ICON_TITLE.width() >= 100, "The icon page's title should keep room for its name, it has " + ICON_TITLE.width());
        helper.assertTrue(TAG_TITLE.width() >= 150, "The tag page's title should keep room for its name, it has " + TAG_TITLE.width());
        helper.succeed();
    }

    /**
     * The Contents, the Items and the Attributes pages keep their boxes inside the content area with {@link SealLayout#PAD} pixels to every edge.
     */
    public static void sealBoxesKeepPadding(GameTestHelper helper) {
        Box inset = SealLayout.GRID_INSET;
        int left = SealLayout.gridCellX(0) - inset.x();
        int top = SealLayout.gridCellY(0) - inset.y();
        int right = inset.right() - (SealLayout.gridCellX(SealLayout.GRID_COLUMNS - 1) + SealLayout.SLOT);
        int bottom = inset.bottom() - (SealLayout.gridCellY(SealLayout.GRID_CAPACITY - 1) + SealLayout.SLOT);
        helper.assertTrue(left == SealLayout.PAD && top == SealLayout.PAD && right == SealLayout.PAD && bottom == SealLayout.PAD,
                "The entry grid should keep " + SealLayout.PAD + " pixels on every side, it has left " + left + ", top " + top + ", right " + right
                        + ", bottom " + bottom);

        Box detail = SealLayout.DETAIL;
        Box detailInner = SealLayout.DETAIL_INNER;
        helper.assertTrue(detailInner.x() - detail.x() == SealLayout.PAD && detailInner.y() - detail.y() == SealLayout.PAD
                        && detail.right() - detailInner.right() == SealLayout.PAD && detail.bottom() - detailInner.bottom() == SealLayout.PAD,
                "The detail panel's inner area should keep " + SealLayout.PAD + " pixels on every side");
        for (Box part : List.of(SealLayout.DETAIL_ICON, SealLayout.DETAIL_NAME, SealLayout.DETAIL_MATCH, SealLayout.ACTION_MODE,
                SealLayout.ACTION_TAG, SealLayout.ACTION_ICON, SealLayout.ACTION_REMOVE)) {
            helper.assertTrue(detailInner.contains(part), "A detail part should sit inside the detail panel's inner area: " + part);
        }
        helper.succeed();
    }

    /**
     * The detail actions and the attribute buttons sit inside their panels and do not run into each other.
     */
    public static void sealActionsFitTheirPanels(GameTestHelper helper) {
        List<Box> actions = List.of(SealLayout.ACTION_MODE, SealLayout.ACTION_TAG, SealLayout.ACTION_ICON, SealLayout.ACTION_REMOVE);
        for (int first = 0; first < actions.size(); first++) {
            for (int second = first + 1; second < actions.size(); second++) {
                helper.assertTrue(!actions.get(first).overlaps(actions.get(second)), "The detail actions should not overlap");
            }
        }
        helper.assertTrue(SealLayout.DETAIL_INNER.contains(SealLayout.ACTION_REMOVE), "The Remove action should fit the detail panel");

        Box candidates = SealLayout.CANDIDATE_PANEL;
        Box addInner = SealLayout.CANDIDATE_ADD;
        helper.assertTrue(addInner.x() - candidates.x() == SealLayout.PAD && candidates.bottom() - addInner.bottom() == SealLayout.PAD
                        && SealLayout.CANDIDATE_NOT.right() <= candidates.right() - SealLayout.PAD,
                "The candidate buttons should keep the pad inside the candidate panel");
        helper.assertTrue(SealLayout.CANDIDATE_LIST.bottom() + SealLayout.PAD <= SealLayout.CANDIDATE_ADD.y(),
                "The candidate list should end a pad above the Add button");
        helper.succeed();
    }

    /**
     * The tag list and the icon grid take the full page and their rows and cells fit it.
     */
    public static void sealListsFillTheirPage(GameTestHelper helper) {
        Box page = SealLayout.PAGE_INNER;
        helper.assertTrue(page.height() / SealLayout.LIST_ROW_HEIGHT >= 5, "The tag list should show at least five rows");
        helper.assertTrue(page.width() >= 200, "The tag list should use the full page width, it has " + page.width());

        int pickerRight = SealLayout.pickerCellX(SealLayout.PICKER_COLUMNS - 1) + SealLayout.SLOT;
        int pickerBottom = SealLayout.pickerCellY(SealLayout.PICKER_CAPACITY - 1) + SealLayout.SLOT;
        helper.assertTrue(page.contains(new Box(SealLayout.PICKER_X, SealLayout.PICKER_Y, SealLayout.PICKER_WIDTH,
                        SealLayout.PICKER_ROWS * SealLayout.SLOT)),
                "The icon grid should sit inside the page");
        helper.assertTrue(pickerRight <= page.right() && pickerBottom <= page.bottom(), "The icon grid should not run past the page");
        helper.assertTrue(SealLayout.PICKER_X - page.x() == page.right() - pickerRight, "The icon grid should be centred in the page");
        helper.succeed();
    }

    /**
     * The attribute rules: the rows and the scroll buttons sit inside the rule panel's inner area, and the row's parts do not overlap.
     */
    public static void sealRulesFitTheirColumn(GameTestHelper helper) {
        Box rules = SealLayout.RULE_PANEL;
        Box inner = new Box(rules.x() + SealLayout.PAD, rules.y() + SealLayout.PAD, rules.width() - 2 * SealLayout.PAD,
                rules.height() - 2 * SealLayout.PAD);
        for (int row = 0; row < SealLayout.RULE_ROWS; row++) {
            int y = SealLayout.ruleRowY(row);
            Box label = new Box(SealLayout.RULE_X, y, SealLayout.RULE_LABEL_WIDTH, SealLayout.RULE_ROW_HEIGHT);
            Box invert = new Box(SealLayout.RULE_INVERT_X, y, SealLayout.RULE_INVERT_WIDTH, SealLayout.RULE_ROW_HEIGHT);
            Box remove = new Box(SealLayout.RULE_REMOVE_X, y, SealLayout.RULE_REMOVE_WIDTH, SealLayout.RULE_ROW_HEIGHT);
            helper.assertTrue(inner.contains(label) && inner.contains(invert) && inner.contains(remove),
                    "Rule row " + row + " should sit inside the rule panel's inner area");
            helper.assertTrue(!label.overlaps(invert) && !invert.overlaps(remove), "The parts of rule row " + row + " should not overlap");
            helper.assertTrue(y + SealLayout.RULE_ROW_HEIGHT <= SealLayout.RULE_UP.y(), "Rule row " + row + " should sit above the scroll buttons");
        }
        helper.assertTrue(inner.contains(SealLayout.RULE_UP) && inner.contains(SealLayout.RULE_DOWN),
                "The scroll buttons should sit inside the rule panel's inner area");
        helper.succeed();
    }

    /**
     * Every sprite the seal screen asks for is registered in the golem style and has its texture file in the jar.
     */
    public static void sealSpritesAreRegisteredAndExist(GameTestHelper helper) {
        for (String name : SPRITES) {
            helper.assertTrue(GuiStyles.sprite(name) != null, "The sprite " + name + " should be registered in the golem style");
            String path = "assets/principiamagica/textures/gui/sprites/golem/" + name + ".png";
            helper.assertTrue(SealLayoutGameTests.class.getClassLoader().getResource(path) != null, "The texture " + path + " should exist");
        }
        helper.succeed();
    }
}
