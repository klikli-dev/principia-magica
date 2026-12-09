// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk.client;

import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout;
import com.klikli_dev.principiamagica.content.research.desk.ScribesDeskLayout.Rect;

/**
 * The mouse in one frame of the Scribe's Desk. The screen position is what tooltips are placed at, the desk position is what hit tests use:
 * the desk's layout is relative to the screen's top left, see {@link ScribesDeskLayout}.
 *
 * @param mouseX the mouse x on the screen
 * @param mouseY the mouse y on the screen
 * @param x      the mouse x relative to the desk
 * @param y      the mouse y relative to the desk
 */
record DeskPointer(int mouseX, int mouseY, double x, double y) {

    /**
     * @return the pointer at the screen position, for a desk whose top left corner is at {@code leftPos, topPos}.
     */
    static DeskPointer of(int mouseX, int mouseY, int leftPos, int topPos) {
        return new DeskPointer(mouseX, mouseY, mouseX - leftPos, mouseY - topPos);
    }

    /**
     * @return true if the pointer is inside the rectangle, the left and top edges included.
     */
    boolean over(Rect rect) {
        return ScribesDeskLayout.contains(rect, this.x, this.y);
    }
}
