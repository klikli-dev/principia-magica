// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board;

/**
 * What the recipe button of the order board shows for one recipe, see the JEI button. The button is only there while a bound portable board is held,
 * opens the board on the item, and is disabled, with the reason, only when the last snapshot of that same board says the workshop cannot make the item.
 * An unknown answer is not a refusal: the board itself says so when it opens.
 * <p>
 * Plain logic with no client classes, so the server's game tests can check it.
 */
public final class OrderBoardButtonGate {

    private OrderBoardButtonGate() {
    }

    /**
     * What the button does.
     */
    public enum Shown {
        /** Not shown: no bound board is held. */
        HIDDEN,
        /** Shown, and pressing it opens the board on the item. */
        ENABLED,
        /** Shown, disabled, with the reason as its tooltip: the workshop cannot make the item. */
        CANNOT_MAKE
    }

    /**
     * @param held             whether a bound portable board is held
     * @param snapshotForBoard whether the client's last snapshot is the one of the held board
     * @param craftable        whether that snapshot lists the item as craftable
     * @return what the button shows
     */
    public static Shown of(boolean held, boolean snapshotForBoard, boolean craftable) {
        if (!held) {
            return Shown.HIDDEN;
        }
        return snapshotForBoard && !craftable ? Shown.CANNOT_MAKE : Shown.ENABLED;
    }
}
