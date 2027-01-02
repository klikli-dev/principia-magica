// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.client;

import com.klikli_dev.principiamagica.content.stylus.world.PassageAnchors;
import com.klikli_dev.principiamagica.content.stylus.world.PassageTeleport;
import com.klikli_dev.principiamagica.network.Networking;
import com.klikli_dev.principiamagica.network.messages.MessagePassageAnchorElevator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.event.level.LevelEvent;

/**
 * Client-side edge-triggered input for vertical Travel Anchor elevator travel. Pressing jump while standing on an
 * anchor sends an upward request (and suppresses the local jump so there is no leftover hop on arrival); pressing
 * crouch sends a downward request. Holding either key does not chain across multiple floors, and crouching before
 * stepping onto an anchor does not trigger a transfer.
 */
public final class PassageAnchorElevatorInput {

    private static boolean jumpWasDown;
    private static boolean crouchWasDown;
    /**
     * True while the jump press that triggered an elevator ride is still held. The teleport can arrive a
     * tick or two after the press, so jump stays suppressed for the whole held press; otherwise the still
     * held key would fire a vanilla hop on the arrival anchor.
     */
    private static boolean jumpConsumed;

    private PassageAnchorElevatorInput() {
    }

    public static void reset() {
        jumpWasDown = false;
        crouchWasDown = false;
        jumpConsumed = false;
    }

    public static void onLoggingIn(ClientPlayerNetworkEvent.LoggingIn event) {
        reset();
    }

    public static void onClone(ClientPlayerNetworkEvent.Clone event) {
        reset();
    }

    public static void onLoggingOut(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
    }

    public static void onLevelUnload(LevelEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            reset();
        }
    }

    public static void onMovementInputUpdate(MovementInputUpdateEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = event.getEntity();
        ClientLevel level = minecraft.level;
        if (level == null || player != minecraft.player) {
            return;
        }
        Input input = event.getInput().keyPresses;
        boolean jumpDown = input.jump();
        boolean crouchDown = input.shift();
        if (minecraft.screen != null || !minecraft.isWindowActive()) {
            jumpWasDown = jumpDown;
            crouchWasDown = crouchDown;
            jumpConsumed = false;
            return;
        }
        boolean jumpPressed = jumpDown && !jumpWasDown;
        boolean crouchPressed = crouchDown && !crouchWasDown;
        jumpWasDown = jumpDown;
        crouchWasDown = crouchDown;

        if (!jumpDown) {
            jumpConsumed = false;
        } else if (jumpConsumed) {
            event.getInput().keyPresses = new Input(
                    input.forward(), input.backward(), input.left(), input.right(),
                    false, input.shift(), input.sprint()
            );
        }

        if (!jumpPressed && !crouchPressed) {
            return;
        }
        if (!PassageTeleport.canUseElevator(player)) {
            return;
        }
        BlockPos source = PassageAnchors.standingAnchorPos(level, player);
        if (source == null) {
            return;
        }
        if (jumpPressed && PassageTeleport.hasVerticalTarget(level, source,
                ClientPassageAnchors.positions(), true, player.position())) {
            event.getInput().keyPresses = new Input(
                    input.forward(), input.backward(), input.left(), input.right(),
                    false, input.shift(), input.sprint()
            );
            jumpConsumed = true;
            Networking.sendToServer(new MessagePassageAnchorElevator(true));
            return;
        }
        if (crouchPressed && PassageTeleport.hasVerticalTarget(level, source,
                ClientPassageAnchors.positions(), false, player.position())) {
            Networking.sendToServer(new MessagePassageAnchorElevator(false));
        }
    }
}
