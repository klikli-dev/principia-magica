// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.codedefinedgui.api.widget.tab.TabIcon;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.seal.client.SealLayout;
import com.klikli_dev.principiamagica.content.seal.client.SealLayout.Box;
import net.minecraft.gametest.framework.GameTestHelper;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

/**
 * Checks the seal screen's layout numbers and the sprites it draws. The layout is pure numbers shared by the screen and the layout tests, so
 * these tests need no client. They check that every page sits inside the content area, that the parts of a page do not overlap, that every
 * box that holds parts keeps {@link SealLayout#PAD} pixels to its own edge, that the screen fits Minecraft's smallest GUI size, that the
 * columns and buttons fit their text, and that every sprite the screen asks for is registered and has its texture file in the jar.
 */
public class SealLayoutGameTests {

    /**
     * The smallest GUI size Minecraft guarantees, which the screen must fit at.
     */
    private static final int MIN_GUI_WIDTH = 320;
    private static final int MIN_GUI_HEIGHT = 240;

    /**
     * The library's tab geometry: its icon is drawn at this offset into the tab, a tab is 32 pixels wide and its icon 16, and an unselected tab is
     * clipped at the panel's edge, which is 28 pixels in. These are the library's constants, copied here.
     */
    private static final int LIBRARY_TAB_ICON_X = 6;
    private static final int LIBRARY_TAB_ICON_Y = 6;
    private static final int ICON_SIZE = 16;
    private static final int TAB_CLIP_X = 28;

    /**
     * The sprite names the seal screen and its pages draw, all of them through {@link GuiStyles#sprite(String)}.
     */
    private static final List<String> SPRITES = List.of("button", "button_hover", "button_disabled",
            "icon_contents", "inset", "inventory_panel", "panel", "slot", "toggle_on", "toggle_off", "toggle_on_hover", "toggle_off_hover");

    /**
     * The parts of each page, in content coordinates. Every one must sit in the content area and must not overlap its siblings.
     */
    private static final Box TITLE = new Box(0, 0, SealLayout.TITLE_WIDTH, SealLayout.BUTTON_HEIGHT);
    private static final Box ITEMS_TITLE = new Box(0, 0, SealLayout.ITEMS_TITLE_WIDTH, SealLayout.BUTTON_HEIGHT);
    private static final Box TAG_TITLE = new Box(0, 0, SealLayout.BACK_BUTTON.x() - SealLayout.PAD, SealLayout.BUTTON_HEIGHT);
    /**
     * The Items page of a deny list has the grid and the switches. An allow list adds the keep-in-stock parts under the switches.
     */
    private static final List<Box> ITEMS_PAGE = List.of(ITEMS_TITLE, SealLayout.INFO_ICON, SealLayout.GRID_INSET, SealLayout.OPTIONS_INSET);
    private static final List<Box> ITEMS_ALLOW_PAGE = List.of(ITEMS_TITLE, SealLayout.INFO_ICON, SealLayout.GRID_INSET, SealLayout.OPTIONS_INSET,
            SealLayout.STOCK_LABEL, SealLayout.STOCK_FIELD, SealLayout.STOCK_CLEAR);
    private static final List<Box> TAG_PAGE = List.of(TAG_TITLE, SealLayout.BACK_BUTTON, SealLayout.PAGE);
    private static final List<Box> ICON_PAGE = List.of(TAG_TITLE, SealLayout.BACK_BUTTON, SealLayout.PAGE);
    private static final List<Box> ATTRIBUTES_PAGE = List.of(TITLE, SealLayout.ATTRIBUTE_MODE, SealLayout.REFERENCE_PANEL,
            SealLayout.CANDIDATE_PANEL, SealLayout.RULE_PANEL);
    private static final List<Box> CHOOSER_PAGE = List.of(TAG_TITLE, SealLayout.BACK_BUTTON, SealLayout.PAGE);
    private static final List<Box> CHOOSER_PARTS = List.of(SealLayout.CHOOSER_SEARCH, SealLayout.CHOOSER_GRID);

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
     * The whole screen, the panel with the player's inventory below it, fits Minecraft's smallest GUI size. The panel and the player's inventory panel sit inside the screen,
     * and the inventory panel is centred under the main panel.
     */
    public static void sealScreenFitsTheSmallestGui(GameTestHelper helper) {
        helper.assertTrue(SealLayout.WIDTH <= MIN_GUI_WIDTH && SealLayout.HEIGHT <= MIN_GUI_HEIGHT,
                "The seal screen should fit " + MIN_GUI_WIDTH + " by " + MIN_GUI_HEIGHT + ", it is " + SealLayout.WIDTH + " by " + SealLayout.HEIGHT);
        Box screen = new Box(0, 0, SealLayout.WIDTH, SealLayout.HEIGHT);
        helper.assertTrue(screen.contains(new Box(SealLayout.PANEL_X, SealLayout.PANEL_Y, SealLayout.PANEL_WIDTH, SealLayout.PANEL_HEIGHT)),
                "The main panel should sit inside the screen");
        helper.assertTrue(screen.contains(new Box(SealLayout.INVENTORY_PANEL_X, SealLayout.INVENTORY_PANEL_Y,
                        SealLayout.INVENTORY_PANEL_WIDTH, SealLayout.INVENTORY_PANEL_HEIGHT)),
                "The inventory panel should sit inside the screen");
        int leftGap = SealLayout.INVENTORY_PANEL_X - SealLayout.PANEL_X;
        int rightGap = (SealLayout.PANEL_X + SealLayout.PANEL_WIDTH) - (SealLayout.INVENTORY_PANEL_X + SealLayout.INVENTORY_PANEL_WIDTH);
        helper.assertTrue(leftGap == rightGap, "The inventory panel should be centred under the main panel, its gaps are " + leftGap + " and " + rightGap);
        helper.succeed();
    }

    /**
     * Every page's parts fit the content area, and no two of a page's parts overlap.
     */
    public static void sealPagesFitAndDoNotOverlap(GameTestHelper helper) {
        Box content = new Box(0, 0, SealLayout.CONTENT_WIDTH, SealLayout.CONTENT_HEIGHT);
        for (List<Box> page : List.of(ITEMS_PAGE, ITEMS_ALLOW_PAGE, TAG_PAGE, ICON_PAGE, ATTRIBUTES_PAGE, CHOOSER_PAGE)) {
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
     * The title's text ends before the first button of its band, on every page that has buttons in the band, and the title of a page with a
     * Back button fits the width left of it.
     */
    public static void sealTitlesStopBeforeTheirButtons(GameTestHelper helper) {
        helper.assertTrue(TITLE.right() + SealLayout.PAD <= SealLayout.ATTRIBUTE_MODE.x(),
                "The attributes title should stop a pad before the mode button");
        helper.assertTrue(ITEMS_TITLE.right() + SealLayout.PAD == SealLayout.INFO_ICON.x() && SealLayout.INFO_ICON.right() == SealLayout.CONTENT_WIDTH,
                "The info icon should end the Items title band, a pad after the title");
        helper.assertTrue(TAG_TITLE.width() >= 150, "The tag and icon page titles should keep room for their names, they have " + TAG_TITLE.width());
        helper.succeed();
    }

    /**
     * The entry grid keeps its box around the slots with {@link SealLayout#PAD} pixels to every edge, and it is a pad above the switches.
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

        helper.succeed();
    }

    /**
     * The Items page is one centred column as wide as the grid's inset. The group of the grid inset, the switches' inset and the keep-in-stock row,
     * each a gap of 4 pixels apart, is centred between the title band and the content's bottom: the grid sits at 19, the switches at 67 and the
     * stock row at 107. The switches' inset keeps two pixels of padding around two 16 pixel rows.
     */
    public static void sealItemsColumnIsCentredAndStacked(GameTestHelper helper) {
        Box grid = SealLayout.GRID_INSET;
        Box options = SealLayout.OPTIONS_INSET;
        helper.assertTrue(grid.y() == 19 && grid.height() == 44 && grid.bottom() == 63,
                "The grid inset should sit at 19 and be 44 high, it is at " + grid.y() + " with height " + grid.height());
        helper.assertTrue(grid.width() == 170, "The grid inset should be 170 pixels wide, it is " + grid.width());
        helper.assertTrue(options.x() == grid.x() && options.width() == grid.width(),
                "The switches' inset should be as wide as the grid's inset, it is " + options.width());
        helper.assertTrue(options.x() * 2 + options.width() == SealLayout.CONTENT_WIDTH, "The column should be centred in the content");
        helper.assertTrue(options.y() == 67 && options.height() == 36 && options.bottom() == 103,
                "The switches' inset should sit at 67 and be 36 high, it is at " + options.y() + " with height " + options.height());
        Box stock = SealLayout.STOCK_ROW;
        helper.assertTrue(stock.y() == options.bottom() + SealLayout.ITEMS_GAP && stock.bottom() == 119,
                "The stock row should sit a gap under the switches and end at 119, it is " + stock);
        int top = SealLayout.TITLE_BAND.bottom() + SealLayout.PAD;
        helper.assertTrue(grid.y() - top == SealLayout.CONTENT_HEIGHT - stock.bottom(),
                "The free space above and below the group should be equal, above " + (grid.y() - top) + " and below " + (SealLayout.CONTENT_HEIGHT - stock.bottom()));

        Box list = SealLayout.OPTIONS_LIST;
        helper.assertTrue(list.x() - options.x() == SealLayout.OPTION_PAD && options.right() - list.right() == SealLayout.OPTION_PAD
                        && list.y() - options.y() == SealLayout.OPTION_PAD && options.bottom() - list.bottom() == SealLayout.OPTION_PAD,
                "The switch rows should keep " + SealLayout.OPTION_PAD + " pixels of padding inside their inset");
        helper.assertTrue(list.height() == 2 * SealLayout.OPTION_ROW_HEIGHT && SealLayout.OPTION_ROW_HEIGHT == 16,
                "The two switch rows should be 16 pixels each");
        helper.succeed();
    }

    /**
     * The keep-in-stock row sits a gap under the switches, inside the content. Its label, amount field and Clear button sit in the row, the label
     * and the field keep a pad between them, and the field is wide enough for four digits.
     */
    public static void sealStockRowFitsUnderTheSwitches(GameTestHelper helper) {
        Box row = SealLayout.STOCK_ROW;
        helper.assertTrue(row.y() == SealLayout.OPTIONS_INSET.bottom() + SealLayout.ITEMS_GAP && row.bottom() <= SealLayout.CONTENT_HEIGHT,
                "The stock row should sit a gap under the switches, inside the content, it is " + row);
        helper.assertTrue(row.contains(SealLayout.STOCK_LABEL) && row.contains(SealLayout.STOCK_FIELD) && row.contains(SealLayout.STOCK_CLEAR),
                "The label, the amount field and the Clear button should sit in the stock row");
        helper.assertTrue(SealLayout.STOCK_LABEL.right() + SealLayout.PAD <= SealLayout.STOCK_FIELD.x(),
                "The stock label should keep a pad to the amount field");
        helper.assertTrue(SealLayout.STOCK_FIELD.right() + SealLayout.PAD <= SealLayout.STOCK_CLEAR.x(),
                "The amount field should keep a pad to the Clear button");
        helper.assertTrue(SealLayout.STOCK_FIELD.width() >= 30, "The amount field should fit four digits, it is " + SealLayout.STOCK_FIELD.width() + " wide");
        helper.succeed();
    }

    /**
     * The attribute columns and their buttons keep the pad to their panels, the buttons do not overlap, and the list ends a pad above the buttons.
     */
    public static void sealAttributeColumnsFitTheirButtons(GameTestHelper helper) {
        Box candidates = SealLayout.CANDIDATE_PANEL;
        Box add = SealLayout.CANDIDATE_ADD;
        helper.assertTrue(add.x() - candidates.x() == SealLayout.PAD && candidates.bottom() - add.bottom() == SealLayout.PAD
                        && SealLayout.CANDIDATE_NOT.right() <= candidates.right() - SealLayout.PAD,
                "The candidate buttons should keep the pad inside the candidate panel");
        helper.assertTrue(SealLayout.CANDIDATE_LIST.bottom() + SealLayout.PAD <= add.y(), "The candidate list should end a pad above the Add button");

        Box rules = SealLayout.RULE_PANEL;
        helper.assertTrue(SealLayout.RULE_LIST.bottom() + SealLayout.PAD <= SealLayout.RULE_INVERT.y(), "The rule list should end a pad above the rule buttons");
        helper.assertTrue(SealLayout.RULE_CLEAR.bottom() <= rules.bottom() - SealLayout.PAD,
                "The Remove all button should keep the pad to the bottom of the rule panel");
        helper.assertTrue(SealLayout.RULE_CLEAR.x() - rules.x() == SealLayout.PAD && rules.right() - SealLayout.RULE_CLEAR.right() == SealLayout.PAD,
                "The Remove all button should keep the pad to both sides of the rule panel");
        helper.assertTrue(!SealLayout.RULE_INVERT.overlaps(SealLayout.RULE_REMOVE) && !SealLayout.RULE_INVERT.overlaps(SealLayout.RULE_CLEAR)
                        && !SealLayout.RULE_REMOVE.overlaps(SealLayout.RULE_CLEAR),
                "The rule buttons should not overlap");
        helper.succeed();
    }

    /**
     * The rule list and the candidate list show at least three rows, and the columns are balanced: the rule column is at most twice the width of
     * the candidate column, and both fit their text at the smallest width of the screen.
     */
    public static void sealColumnsAreBalancedAndReadable(GameTestHelper helper) {
        int rows = SealLayout.RULE_LIST.height() / SealLayout.RULE_ROW_HEIGHT;
        helper.assertTrue(rows >= 3, "The rule list should show at least three rows, it shows " + rows);
        int candidateRows = SealLayout.CANDIDATE_LIST.height() / SealLayout.CANDIDATE_ROW_HEIGHT;
        helper.assertTrue(candidateRows >= 3, "The candidate list should show at least three rows, it shows " + candidateRows);
        helper.assertTrue(SealLayout.RULE_PANEL.width() <= 2 * SealLayout.CANDIDATE_PANEL.width(), "The rule column should not be more than twice the candidate column");
        helper.assertTrue(SealLayout.RULE_LIST.width() >= 120, "The rule list should keep 120 pixels for its text, it has " + SealLayout.RULE_LIST.width());
        helper.assertTrue(SealLayout.CANDIDATE_LIST.width() >= 100, "The candidate list should keep 100 pixels for its text, it has " + SealLayout.CANDIDATE_LIST.width());
        helper.succeed();
    }

    /**
     * The reference panel: the slot, the name and the count, and the display choice at its right, all inside the panel with the pad, and the
     * display choice tall enough for its icon.
     */
    public static void sealReferencePanelFits(GameTestHelper helper) {
        Box panel = SealLayout.REFERENCE_PANEL;
        Box inner = new Box(panel.x() + SealLayout.PAD, panel.y(), panel.width() - 2 * SealLayout.PAD, panel.height());
        List<Box> parts = List.of(SealLayout.REFERENCE_SLOT, SealLayout.REFERENCE_NAME, SealLayout.REFERENCE_COUNT, SealLayout.DISPLAY_CHOICE);
        for (Box part : parts) {
            helper.assertTrue(panel.contains(part), "A reference part should sit inside the reference panel: " + part);
        }
        for (int first = 0; first < parts.size(); first++) {
            for (int second = first + 1; second < parts.size(); second++) {
                helper.assertTrue(!parts.get(first).overlaps(parts.get(second)), "The reference parts should not overlap");
            }
        }
        helper.assertTrue(SealLayout.DISPLAY_CHOICE.right() <= panel.right() - SealLayout.PAD, "The display choice should keep the pad to the panel's right");
        helper.assertTrue(SealLayout.DISPLAY_CHOICE.height() >= SealLayout.ICON, "The display choice should be tall enough for its icon");
        helper.assertTrue(SealLayout.DISPLAY_CHOICE.width() >= 114, "The display button should be 114 pixels wide for its label, it is " + SealLayout.DISPLAY_CHOICE.width());
        helper.assertTrue(inner.width() >= 200, "The reference panel should keep room for its name and the display choice");
        helper.succeed();
    }

    /**
     * The chooser's grid is centred in the page, and it fits the page's inner area.
     */
    public static void sealGridsFillTheirPage(GameTestHelper helper) {
        Box page = SealLayout.PAGE_INNER;
        Box grid = SealLayout.CHOOSER_GRID;
        helper.assertTrue(page.contains(grid), "The chooser's grid should sit inside the page");
        helper.assertTrue(grid.x() - page.x() == page.right() - grid.right(), "The chooser's grid should be centred in the page");
        helper.succeed();
    }

    /**
     * The chooser is the search and then the grid, with a pad between them, the grid shows four whole rows, and both fit the page's inner area and do
     * not overlap. The page's inner area has room for the search, the pad and the grid.
     */
    public static void sealChooserPageFits(GameTestHelper helper) {
        Box inner = SealLayout.PAGE_INNER;
        for (Box part : CHOOSER_PARTS) {
            helper.assertTrue(inner.contains(part), "A chooser part should sit inside the page's inner area: " + part);
        }
        for (int first = 0; first < CHOOSER_PARTS.size(); first++) {
            for (int second = first + 1; second < CHOOSER_PARTS.size(); second++) {
                helper.assertTrue(!CHOOSER_PARTS.get(first).overlaps(CHOOSER_PARTS.get(second)), "The chooser parts should not overlap");
            }
        }
        helper.assertTrue(SealLayout.CHOOSER_GRID.y() - SealLayout.CHOOSER_SEARCH.bottom() == SealLayout.PAD,
                "The grid should sit a pad under the search");
        helper.assertTrue(SealLayout.CHOOSER_ROWS == 4, "The chooser's grid should show four rows, it shows " + SealLayout.CHOOSER_ROWS);
        helper.assertTrue(SealLayout.CHOOSER_GRID.height() == SealLayout.CHOOSER_ROWS * SealLayout.SLOT, "The chooser's grid should show whole rows");
        helper.assertTrue(SealLayout.CHOOSER_GRID.width() == SealLayout.PICKER_WIDTH, "The chooser's grid should keep the width of the scrolling grid");
        helper.succeed();
    }

    /**
     * Every text button of the screen is as tall as a button and wide enough for a short label. The labels themselves are cut to the button's width
     * with a tooltip, so this is a floor, not a fit.
     */
    public static void sealButtonsFitTheirBoxes(GameTestHelper helper) {
        List<Box> buttons = List.of(SealLayout.BACK_BUTTON, SealLayout.ATTRIBUTE_MODE, SealLayout.CANDIDATE_ADD, SealLayout.CANDIDATE_NOT,
                SealLayout.RULE_INVERT, SealLayout.RULE_REMOVE, SealLayout.RULE_CLEAR);
        for (Box button : buttons) {
            helper.assertTrue(button.height() == SealLayout.BUTTON_HEIGHT, "A button should be " + SealLayout.BUTTON_HEIGHT + " pixels tall: " + button);
            helper.assertTrue(button.width() >= 40, "A button should be at least 40 pixels wide: " + button);
        }
        helper.assertTrue(SealLayout.RULE_CLEAR.width() >= 100, "The Remove all button should span the rule column, it is " + SealLayout.RULE_CLEAR.width() + " wide");
        helper.succeed();
    }

    /**
     * The opaque pixel bounds of a golem sprite, as {minX, maxX, minY, maxY}, counting only the columns left of the clip.
     */
    private static int[] opaqueBounds(GameTestHelper helper, String name, int clipX) {
        String path = "assets/principiamagica/textures/gui/sprites/golem/" + name + ".png";
        helper.assertTrue(SealLayoutGameTests.class.getClassLoader().getResource(path) != null, "The texture " + path + " should exist");
        try (InputStream stream = SealLayoutGameTests.class.getClassLoader().getResourceAsStream(path)) {
            BufferedImage image = ImageIO.read(stream);
            int[] bounds = {Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE};
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < Math.min(image.getWidth(), clipX); x++) {
                    if (((image.getRGB(x, y) >>> 24) & 0xFF) > 0) {
                        bounds[0] = Math.min(bounds[0], x);
                        bounds[1] = Math.max(bounds[1], x);
                        bounds[2] = Math.min(bounds[2], y);
                        bounds[3] = Math.max(bounds[3], y);
                    }
                }
            }
            return bounds;
        } catch (IOException e) {
            throw new IllegalStateException("The texture " + path + " should be readable", e);
        }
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

    /**
     * A tab icon of any kind goes through the mod's wrapper, so the item icon of the job tab is drawn where the sprite icons are. The wrapped
     * icon's centre, the drawn x plus half of the 16 pixel icon, must match the visible centre of the tab in both states, as measured from the
     * tab art: the selected tab, and the unselected one as the panel clips it.
     */
    public static void tabIconsOfAnyKindCentreAlike(GameTestHelper helper) {
        List<Integer> drawn = new ArrayList<>();
        TabIcon item = (graphics, x, y) -> drawn.add(x);
        GuiStyles.tabIcon(item).extract(null, LIBRARY_TAB_ICON_X, LIBRARY_TAB_ICON_Y);
        helper.assertTrue(drawn.size() == 1 && drawn.get(0) == LIBRARY_TAB_ICON_X + GuiStyles.TAB_ICON_SHIFT,
                "The wrapper should draw the icon at the library's x plus the shift, it drew " + drawn);

        double iconCentreX = drawn.get(0) + (ICON_SIZE - 1) / 2.0;
        int[] selected = opaqueBounds(helper, "tab_selected", Integer.MAX_VALUE);
        int[] unselected = opaqueBounds(helper, "tab", TAB_CLIP_X);
        for (int[] bounds : List.of(selected, unselected)) {
            double visibleX = (bounds[0] + bounds[1]) / 2.0;
            helper.assertTrue(Math.abs(visibleX - iconCentreX) <= 0.5,
                    "The wrapped icon's centre should match the tab's visible centre within half a pixel: icon " + iconCentreX + ", tab " + visibleX);
        }
        helper.succeed();
    }
}
