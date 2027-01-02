// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.archaeology.scarab.client;

import com.klikli_dev.principiamagica.content.archaeology.scarab.SeekingScarabItem;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageCycleScarabTarget;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.InputEvent;

/**
 * Handles Shift+Scroll while holding a Seeking Scarab to cycle its attuned site target.
 */
public final class ScarabInput {

    private ScarabInput() {
    }

    public static void onMouseScrolling(InputEvent.MouseScrollingEvent event) {
        if (event.isCanceled() || event.getScrollDeltaY() == 0.0) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.screen != null || !player.isShiftKeyDown()) {
            return;
        }

        if (SeekingScarabItem.heldScarab(player) == null) {
            return;
        }

        int delta = event.getScrollDeltaY() > 0 ? -1 : 1;
        event.setCanceled(true);
        Networking.sendToServer(new MessageCycleScarabTarget(delta));
    }
}
