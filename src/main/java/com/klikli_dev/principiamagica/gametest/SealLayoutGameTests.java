// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.seal.client.SealLayout;
import com.klikli_dev.principiamagica.content.seal.client.SealLayout.Box;
import com.klikli_dev.codedefinedgui.premade.filter.attribute.AttributeFilterMode;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;

/**
 * Checks the seal screen's layout numbers and the sprites it draws. The layout is pure numbers shared by the screen and the preview tool, so
 * these tests need no client: they check that every box sits inside the content area, that the boxes of one page do not overlap, that the
 * panels keep equal padding, and that every sprite the screen asks for is registered and has a texture file.
 */
public class SealLayoutGameTests {

    /**
     * The sprite names the seal screen and its pages draw, all of them through {@link GuiStyles#sprite(String)}.
     */
    private static final List<String> SPRITES = List.of("button_selected", "cartouche", "inset", "inventory_panel", "panel", "slot");

    /**
     * The panels of each page: every one must sit in the content area and must not overlap its siblings.
     */
    private static final List<Box> CONTENTS_PAGE = List.of(SealLayout.SHOWCASE, SealLayout.CONTENTS_HINT);
    private static final List<Box> ITEMS_PAGE = List.of(SealLayout.GRID_INSET, SealLayout.DETAIL);
    private static final List<Box> ATTRIBUTES_PAGE = List.of(SealLayout.REFERENCE_PANEL, SealLayout.CANDIDATE_PANEL, SealLayout.RULE_PANEL);

    /**
     * Every page's panels fit the content area, and no two of a page's panels overlap.
     */
    public static void sealPanelsFitAndDoNotOverlap(GameTestHelper helper) {
        for (List<Box> page : List.of(CONTENTS_PAGE, ITEMS_PAGE, ATTRIBUTES_PAGE)) {
            for (int first = 0; first < page.size(); first++) {
                Box a = page.get(first);
                helper.assertTrue(SealLayout.CONTENT.contains(a), "A panel should sit inside the content area: " + a);
                for (int second = first + 1; second < page.size(); second++) {
                    helper.assertTrue(!a.overlaps(page.get(second)), "Two panels of a page should not overlap: " + a + " and " + page.get(second));
                }
            }
        }
        helper.succeed();
    }

    /**
     * The Items page: the slot grid's cells sit inside its inset with {@link SealLayout#PAD} pixels on all four sides, and the detail panel's
     * parts sit inside the panel with the same padding.
     */
    public static void sealGridKeepsEqualPadding(GameTestHelper helper) {
        Box inset = SealLayout.GRID_INSET;
        int left = SealLayout.gridCellX(0) - inset.x();
        int top = SealLayout.gridCellY(0) - inset.y();
        int right = inset.right() - (SealLayout.gridCellX(SealLayout.GRID_COLUMNS - 1) + SealLayout.SLOT);
        int bottom = inset.bottom() - (SealLayout.gridCellY(SealLayout.GRID_CAPACITY - 1) + SealLayout.SLOT);
        helper.assertTrue(left == SealLayout.PAD && top == SealLayout.PAD && right == SealLayout.PAD && bottom == SealLayout.PAD,
                "The grid should keep " + SealLayout.PAD + " pixels on every side, it has left " + left + ", top " + top + ", right " + right + ", bottom " + bottom);

        Box detail = SealLayout.DETAIL;
        helper.assertTrue(SealLayout.DETAIL_LEFT.x() - detail.x() == SealLayout.PAD && SealLayout.DETAIL_LEFT.y() - detail.y() == SealLayout.PAD,
                "The detail panel's left column should start one pad inside the panel");
        helper.assertTrue(SealLayout.DETAIL_RIGHT.right() == detail.right() - SealLayout.PAD
                        && SealLayout.DETAIL_RIGHT.bottom() == detail.bottom() - SealLayout.PAD,
                "The detail panel's right column should end one pad inside the panel");
        helper.assertTrue(!SealLayout.DETAIL_LEFT.overlaps(SealLayout.DETAIL_RIGHT), "The detail columns should not overlap");
        helper.succeed();
    }

    /**
     * The Items grid, the tag chooser and the icon picker fit their panels and each other, and the rule list's rows and scroll buttons fit the
     * Attributes rule panel.
     */
    public static void sealRowsFitTheirPanels(GameTestHelper helper) {
        helper.assertTrue(SealLayout.DETAIL.contains(SealLayout.MODE_BUTTON) && SealLayout.DETAIL.contains(SealLayout.CHOOSE_ICON_BUTTON),
                "The detail buttons should sit inside the detail panel");
        helper.assertTrue(SealLayout.DETAIL_RIGHT.contains(SealLayout.TAG_LIST), "The tag chooser should sit inside the right column");
        helper.assertTrue(SealLayout.NAV_BACK.right() <= SealLayout.DETAIL_RIGHT.right(), "The navigation row should fit the right column");

        int pickerRight = SealLayout.pickerCellX(SealLayout.PICKER_COLUMNS - 1) + SealLayout.SLOT;
        int pickerBottom = SealLayout.pickerCellY(SealLayout.PICKER_CAPACITY - 1) + SealLayout.SLOT;
        helper.assertTrue(SealLayout.PICKER_X >= SealLayout.DETAIL_RIGHT.x() && pickerRight <= SealLayout.DETAIL_RIGHT.right(),
                "The icon picker's columns should fit the right column");
        helper.assertTrue(pickerBottom <= SealLayout.NAV_Y, "The icon picker should end above the navigation row");

        Box rules = SealLayout.RULE_PANEL;
        for (int row = 0; row < SealLayout.RULE_ROWS; row++) {
            int y = SealLayout.ruleRowY(row);
            helper.assertTrue(y >= rules.y() && y + SealLayout.BUTTON_HEIGHT <= SealLayout.RULE_SCROLL_Y, "Rule row " + row + " should sit above the scroll buttons");
        }
        helper.assertTrue(SealLayout.RULE_REMOVE_X + SealLayout.RULE_SMALL_WIDTH <= rules.right() - SealLayout.PAD,
                "The remove button should keep the pad inside the rule panel");
        helper.assertTrue(SealLayout.RULE_INVERT_X + SealLayout.RULE_INVERT_WIDTH <= SealLayout.RULE_REMOVE_X,
                "The invert button should not run into the remove button");
        helper.assertTrue(SealLayout.RULE_X + SealLayout.RULE_LABEL_WIDTH <= SealLayout.RULE_INVERT_X,
                "The rule label should not run into the invert button");
        helper.assertTrue(SealLayout.RULE_DOWN.right() <= rules.right() - SealLayout.PAD, "The scroll buttons should fit the rule panel");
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
