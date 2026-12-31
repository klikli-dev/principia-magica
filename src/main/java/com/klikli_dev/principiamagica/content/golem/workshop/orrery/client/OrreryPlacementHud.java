// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery.client;

import com.klikli_dev.principiamagica.client.hud.InfoRow;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryCapacity;
import com.klikli_dev.principiamagica.content.golem.workshop.orrery.OrreryPlacement;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import java.util.List;

/**
 * The crosshair HUD line of the orrery ghost placement: what placing the held block at the aimed ghost would do, computed with
 * {@link OrreryCapacity} and the orrery's synced research level. Drawn by the common {@code CrosshairHud} panel. Client side only.
 */
public final class OrreryPlacementHud {

    private OrreryPlacementHud() {
    }

    public static List<InfoRow> rows(Minecraft minecraft) {
        if (!OrreryPlacementClient.isActive() || OrreryPlacementClient.aimed() == null) {
            return List.of();
        }
        OrreryPlacement.Preview preview = OrreryPlacementClient.preview();
        if (preview == null) {
            return List.of();
        }
        if (!preview.inRange() || preview.before() == null || preview.after() == null) {
            return List.of(InfoRow.colored(Component.translatable("hud.principiamagica.orrery.placement.outside_range"),
                    InfoRow.NEUTRAL_COLOR));
        }
        if (preview.part() == OrreryCapacity.Part.CLOCK) {
            if (preview.orderGain() > 0) {
                MutableComponent text = Component.translatable("hud.principiamagica.orrery.placement.orders",
                        preview.before().orders(), preview.after().orders());
                if (preview.mirroredPair()) {
                    text.append(Component.translatable("hud.principiamagica.orrery.placement.mirrored_pair"));
                }
                return List.of(InfoRow.plain(text));
            }
            if (preview.clockCapReached()) {
                return List.of(InfoRow.colored(Component.translatable("hud.principiamagica.orrery.placement.clock_cap",
                        OrreryCapacity.MAX_CLOCKS), InfoRow.NEUTRAL_COLOR));
            }
            return List.of(InfoRow.plain(Component.translatable("hud.principiamagica.orrery.placement.orders",
                    preview.before().orders(), preview.after().orders())));
        }
        if (preview.depthGain() > 0) {
            MutableComponent text = Component.translatable("hud.principiamagica.orrery.placement.depth",
                    preview.before().depth(), preview.after().depth());
            if (preview.mirroredPair()) {
                text.append(Component.translatable("hud.principiamagica.orrery.placement.mirrored_pair"));
            }
            return List.of(InfoRow.plain(text));
        }
        if (preview.depthCapped()) {
            return List.of(InfoRow.colored(Component.translatable("hud.principiamagica.orrery.placement.depth_capped"),
                    InfoRow.NEUTRAL_COLOR));
        }
        return List.of(InfoRow.colored(Component.translatable("hud.principiamagica.orrery.placement.depth",
                preview.before().depth(), preview.after().depth()), InfoRow.NEUTRAL_COLOR));
    }
}
