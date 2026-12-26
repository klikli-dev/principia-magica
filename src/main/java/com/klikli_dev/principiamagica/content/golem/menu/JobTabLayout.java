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
}
