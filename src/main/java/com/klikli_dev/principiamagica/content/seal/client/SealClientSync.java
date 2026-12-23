// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import com.klikli_dev.principiamagica.content.seal.SealConfig;
import com.klikli_dev.principiamagica.content.seal.SealMenu;
import com.klikli_dev.principiamagica.content.seal.SealTarget;
import net.minecraft.client.Minecraft;

/**
 * Client side of the seal's config sync: a config the server sends for the seal the player has open is applied to its menu, and the
 * screen is rebuilt for it. Kept apart from the message, so the server never loads the screen.
 */
public final class SealClientSync {

    private SealClientSync() {
    }

    public static void applyConfig(Minecraft minecraft, SealTarget target, SealConfig config) {
        if (minecraft.player == null || !(minecraft.player.containerMenu instanceof SealMenu menu) || !menu.target().equals(target)) {
            return;
        }

        menu.setConfig(config);
        if (minecraft.screen instanceof SealScreen screen) {
            screen.onConfigChanged();
        }
    }
}
