// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.menu;

import com.klikli_dev.codedefinedgui.api.screen.ContentRect;

import java.util.ArrayList;
import java.util.List;

/**
 * Static geometry and order of the job tab of the jobs without a zone, storage and crafting: the axiom and the job's name in a header, with the
 * unlink button and, for a member of a shared group, the member count and the leave button at its right, and below it the list of the golem's
 * containers, grouped by the roles of the job in the order the stylus cycles them. Positions are relative to the golem panel's content, see
 * {@link GolemMenuLayout}.
 */
public final class JobTabLayout {

    public static final int CONTROL_SIZE = 17;
    public static final int CONTROL_Y = 24;
    public static final int CONTROL_GAP = 2;
    public static final int TITLE_X = 28;
    public static final int TITLE_Y = 30;
    public static final int TITLE_HEIGHT = 9;
    /**
     * The member count wraps to two lines, so it is as narrow as the longer of the two.
     */
    public static final int COUNT_WIDTH = 40;

    public static final ContentRect AXIOM_ICON = new ContentRect(8, 26, 16, 16);
    public static final ContentRect INSET = new ContentRect(8, 42, 188, 79);
    public static final int CHECKLIST_ROW_HEIGHT = 12;
    public static final int CHECKLIST_ICON_SIZE = 11;
    public static final int CHECKLIST_MAX_ROWS = 4;
    /**
     * Crafting jobs shrink the container list to make room for the Recipe Tablet strip below it, matching the vertical rhythm of zoned jobs.
     */
    public static final ContentRect CRAFTING_INSET = new ContentRect(8, 42, 188, 52);

    /**
     * Returns the checklist area at the top of {@link #CRAFTING_INSET} for the given number of visible rows (0..4).
     */
    public static ContentRect checklistArea(int rows) {
        int clamped = Math.max(0, Math.min(CHECKLIST_MAX_ROWS, rows));
        return new ContentRect(10, 44, 184, clamped * CHECKLIST_ROW_HEIGHT);
    }

    /**
     * Returns the container scroll list area inside {@link #CRAFTING_INSET}, shifted below {@code openRows} checklist rows.
     */
    public static ContentRect craftingContainerList(int openRows) {
        int used = Math.max(0, Math.min(CHECKLIST_MAX_ROWS, openRows)) * CHECKLIST_ROW_HEIGHT;
        return new ContentRect(10, 44 + used, 184, Math.max(0, CRAFTING_INSET.height() - 4 - used));
    }
    public static final ContentRect TABLET_DIVIDER = new ContentRect(8, 95, 188, 3);
    public static final ContentRect TABLET_STRIP = new ContentRect(8, 99, 188, 22);
    public static final ContentRect TABLET_SLOT_BG = new ContentRect(10, 101, GolemMenuLayout.SLOT_SIZE, GolemMenuLayout.SLOT_SIZE);
    public static final ContentRect TABLET_SLOT = new ContentRect(11, 102, 16, 16);
    public static final ContentRect TABLET_RESULT_ICON = new ContentRect(33, 102, 16, 16);
    public static final ContentRect TABLET_RESULT_TEXT = new ContentRect(53, 106, 139, TITLE_HEIGHT);
    public static final ContentRect TABLET_EMPTY_TEXT = new ContentRect(33, 106, 159, TITLE_HEIGHT);
    /**
     * Lone crafting golem (no order board) controls inside {@link #TABLET_STRIP}: result name, output-stepped amount field, and unlimited toggle.
     */
    public static final ContentRect SELF_RESULT_TEXT = new ContentRect(51, 106, 67, TITLE_HEIGHT);
    public static final ContentRect SELF_AMOUNT_FIELD = new ContentRect(121, 102, 50, 16);
    public static final ContentRect SELF_UNLIMITED_BUTTON = new ContentRect(174, 102, 18, 16);
    public static final ContentRect UNLINK = new ContentRect(INSET.x() + INSET.width() - CONTROL_SIZE, CONTROL_Y, CONTROL_SIZE, CONTROL_SIZE);
    public static final ContentRect LEAVE = new ContentRect(UNLINK.x() - CONTROL_GAP - CONTROL_SIZE, CONTROL_Y, CONTROL_SIZE, CONTROL_SIZE);
    public static final ContentRect COUNT = new ContentRect(LEAVE.x() - CONTROL_GAP - COUNT_WIDTH, CONTROL_Y, COUNT_WIDTH, CONTROL_SIZE);

    private JobTabLayout() {
    }

    /**
     * @return the box of the job's name, which stops before the controls at its right
     */
    public static ContentRect title(boolean shared) {
        int right = shared ? COUNT.x() : UNLINK.x();
        return new ContentRect(TITLE_X, TITLE_Y, right - CONTROL_GAP - TITLE_X, TITLE_HEIGHT);
    }

    /**
     * @return everything in the header of a golem that is, or is not, a member of a shared group
     */
    public static List<ContentRect> header(boolean shared) {
        List<ContentRect> header = new ArrayList<>(List.of(AXIOM_ICON, title(shared), UNLINK));
        if (shared) {
            header.add(COUNT);
            header.add(LEAVE);
        }
        return header;
    }

    /**
     * @return the boxes of the crafting job tab's tablet strip, all lying inside {@link #TABLET_STRIP}
     */
    public static List<ContentRect> tabletStrip() {
        return List.of(TABLET_SLOT_BG, TABLET_RESULT_ICON, TABLET_RESULT_TEXT);
    }

    /**
     * @return the boxes of a lone crafting golem's tablet strip (with amount field and unlimited toggle), all lying inside {@link #TABLET_STRIP}
     */
    public static List<ContentRect> selfTabletStrip() {
        return List.of(TABLET_SLOT_BG, TABLET_RESULT_ICON, SELF_RESULT_TEXT, SELF_AMOUNT_FIELD, SELF_UNLIMITED_BUTTON);
    }
}
