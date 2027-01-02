// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.meridian.client;

import com.klikli_dev.principiamagica.content.golem.client.render.workplace.WorkplaceTargeting;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.WorldPickMode;
import com.klikli_dev.principiamagica.content.meridian.optics.OpticNode;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessageStepOpticPitch;
import com.klikli_dev.principiamagica.registry.DataComponentRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.InputEvent;

/**
 * Handles Crouch+Scroll on aimable Meridian {@link OpticNode} blocks to step their pitch angle up or down.
 * Active when holding an empty main hand or a Copper Stylus without a golem selection or pending corner.
 */
public final class MeridianAimInput {

    private MeridianAimInput() {
    }

    public static void onMouseScrolling(InputEvent.MouseScrollingEvent event) {
        if (event.isCanceled() || event.getScrollDeltaY() == 0.0 || WorldPickMode.isActive()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        ClientLevel level = minecraft.level;
        if (player == null || level == null || minecraft.screen != null || !player.isShiftKeyDown()) {
            return;
        }

        ItemStack stylus = WorkplaceTargeting.heldStylus(player);
        if (stylus != null) {
            if (stylus.has(DataComponentRegistry.STYLUS_SELECTION.get())
                    || WorkplaceTargeting.pendingGlyph(stylus, level) != null) {
                return;
            }
        } else if (!player.getMainHandItem().isEmpty()) {
            return;
        }

        HitResult hit = minecraft.hitResult;
        if (!(hit instanceof BlockHitResult blockHit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        if (!(level.getBlockEntity(blockHit.getBlockPos()) instanceof OpticNode optic) || !optic.isAimable()) {
            return;
        }

        event.setCanceled(true);
        int delta = event.getScrollDeltaY() > 0 ? 1 : -1;
        Networking.sendToServer(new MessageStepOpticPitch(blockHit.getBlockPos(), delta));
    }
}
