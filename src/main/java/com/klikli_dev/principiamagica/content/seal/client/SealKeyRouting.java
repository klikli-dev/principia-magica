// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.mojang.blaze3d.platform.InputConstants;

/**
 * Where a key press on the seal screen goes. Kept apart from the screen, so the gametests can check the decision without a client.
 * <p>
 * While the chooser's search has the focus, every key is typed into it, so the inventory, chat, command, drop, hotbar and JEI keys never act
 * through the screen. Escape is the exception: it closes the chooser. Tab keeps its focus behaviour. Without a focused search, the screen's
 * usual keys apply: Escape and the inventory key close the screen, and the other keys are not handled, so they do not act either.
 */
public final class SealKeyRouting {

    /**
     * Where a key press goes.
     */
    public enum Route {
        /**
         * Escape while the chooser is open: the chooser closes to the Attributes page.
         */
        CLOSE_CHOOSER,
        /**
         * The focused search field takes the key, and the screen does nothing else with it.
         */
        SEARCH,
        /**
         * The screen's usual handling: Escape and the inventory key close the screen, Tab moves the focus, the other keys are not handled.
         */
        DEFAULT
    }

    private SealKeyRouting() {
    }

    /**
     * @param key            the key code of the press
     * @param chooserOpen    whether the display chooser is open
     * @param searchFocused  whether the chooser's search field has the focus
     * @return where the press goes
     */
    public static Route route(int key, boolean chooserOpen, boolean searchFocused) {
        if (key == InputConstants.KEY_ESCAPE && chooserOpen) {
            return Route.CLOSE_CHOOSER;
        }

        if (searchFocused && key != InputConstants.KEY_ESCAPE && key != InputConstants.KEY_TAB) {
            return Route.SEARCH;
        }

        return Route.DEFAULT;
    }
}
