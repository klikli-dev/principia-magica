// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.client.hud.InfoRow;
import com.klikli_dev.principiamagica.content.KeyCombo;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * The crosshair panel shown while {@link WorldPickMode} is active, replacing the block panel.
 * Uses the same key word components as the stylus hints.
 */
public final class WorldPickHud {

    private WorldPickHud() {
    }

    /**
     * @return the lines to display at the crosshair, empty when world pick mode is not active
     */
    public static List<InfoRow> rows() {
        if (!WorldPickMode.isActive()) {
            return List.of();
        }

        boolean pickup = WorldPickMode.isPickup();
        WorldPickMode.Target aimed = WorldPickMode.aimed();
        Component heading = aimed != null
                ? Component.translatable("hud.principiamagica.workshop.pick.aimed", aimed.name(), aimed.distance())
                : Component.translatable(pickup
                ? "hud.principiamagica.workshop.pick.pickup"
                : "hud.principiamagica.workshop.pick.delivery");

        return List.of(
                InfoRow.plain(heading),
                InfoRow.colored(Component.translatable("hud.principiamagica.workshop.pick.choose", KeyCombo.RIGHT_CLICK.component()),
                        InfoRow.NEUTRAL_COLOR),
                InfoRow.colored(Component.translatable(pickup
                                ? "hud.principiamagica.workshop.pick.same_chest"
                                : "hud.principiamagica.workshop.pick.automatic", KeyCombo.CROUCH_RIGHT_CLICK.component()),
                        InfoRow.NEUTRAL_COLOR),
                InfoRow.colored(Component.translatable("hud.principiamagica.workshop.pick.cancel", KeyCombo.ESCAPE.component()),
                        InfoRow.NEUTRAL_COLOR)
        );
    }
}
