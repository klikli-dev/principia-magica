// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.client.hud.InfoRow;
import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

import java.util.List;

/**
 * Crosshair hint for the Travel Anchor block when looked at within reach.
 */
public final class PassageAnchorHud {

    private PassageAnchorHud() {
    }

    public static List<InfoRow> rows(Minecraft minecraft) {
        LocalPlayer player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null || player.isShiftKeyDown()) {
            return List.of();
        }
        if (!(minecraft.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return List.of();
        }
        if (!level.getBlockState(hit.getBlockPos()).is(BlockRegistry.TRAVEL_ANCHOR.get())) {
            return List.of();
        }
        return List.of(InfoRow.colored(Component.translatable("hud.principiamagica.travel_anchor.edit"), InfoRow.NEUTRAL_COLOR));
    }
}
