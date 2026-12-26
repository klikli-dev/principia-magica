// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

/**
 * The lang keys of the display choice's texts that depend on the seal's state. A placed seal shows the container it is on. A held seal has no
 * container until it is placed, so its texts say that the container is shown once it is placed.
 */
public final class SealDisplayWording {

    private SealDisplayWording() {
    }

    /**
     * @param held whether the seal is in the player's hand
     * @return the key of what the seal shows when no item is picked
     */
    public static String shownKey(boolean held) {
        return held ? "gui.principiamagica.seal.display.shows_container.held" : "gui.principiamagica.seal.display.shows_container";
    }

    /**
     * @param held whether the seal is in the player's hand
     * @return the key of the grey line that a second click on the picked item clears the pick with
     */
    public static String clearKey(boolean held) {
        return held ? "gui.principiamagica.seal.display.clear.held" : "gui.principiamagica.seal.display.clear";
    }
}
