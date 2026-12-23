// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight;

import com.klikli_dev.principiamagica.content.sight.client.EyeScreenMode;
import com.klikli_dev.principiamagica.content.sight.client.EyeSlot;
import com.klikli_dev.principiamagica.content.sight.client.SightGlints;
import com.klikli_dev.principiamagica.content.sight.client.SightOres;
import com.klikli_dev.principiamagica.content.sight.client.SightPreviews;
import com.klikli_dev.principiamagica.registry.MobEffectRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Client side of the Sight. Watches the Sight effect of the local player and calls the hooks when it is gained or lost. The reading UX of the
 * eye slot and the eye button starts from {@link #isActive()}.
 */
public final class ClientSight {

    private static boolean active;

    private ClientSight() {
    }

    /**
     * @return true while the local player has the Sight.
     */
    public static boolean isActive() {
        return active;
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        boolean now = player != null && player.hasEffect(MobEffectRegistry.SIGHT);
        if (now == active) {
            return;
        }
        active = now;
        if (now) {
            onGained();
        } else {
            onLost();
        }
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        active = false;
        EyeSlot.reset();
        EyeScreenMode.reset();
        SightGlints.reset();
        SightOres.reset();
        SightPreviews.reset();
    }

    /**
     * Client hook: the local player gained the Sight. Called once, when the effect appears.
     */
    public static void onGained() {
    }

    /**
     * Client hook: the local player lost the Sight, by running out or by the effect being removed. Called once. The eye slot is left, the
     * vanilla selection never moved, see {@link EyeSlot}.
     */
    public static void onLost() {
        EyeSlot.reset();
        EyeScreenMode.reset();
        SightGlints.retireAll();
        SightOres.reset();
        SightPreviews.reset();
    }
}
