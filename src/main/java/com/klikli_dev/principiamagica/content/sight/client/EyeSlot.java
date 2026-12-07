// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.content.sight.ClientSight;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

/**
 * The eye slot of the hotbar, the tenth slot that the Sight adds after slot 9. The eye only reads: selecting it leaves the vanilla selection
 * alone, so the held item stays the same. While it is selected, attack, use and pick-block are suppressed.
 * <p>
 * The eye is entered by scrolling past slot 9 forward or before slot 1 backward (unless {@link ClientConfig#SIGHT_EYE_SCROLL_SLOT} is off), or
 * by the Sight Eye key, which toggles it. It is left by a hotbar key, by any scroll, or when the Sight ends. Scrolling out of the eye goes to
 * slot 1 forward and slot 9 backward, the same wrap as the hotbar.
 */
public final class EyeSlot {

    /**
     * The index of the eye in the ring of the hotbar, right after the nine slots.
     */
    public static final int EYE_INDEX = Inventory.SELECTION_SIZE;

    /**
     * The ring of the hotbar with the eye: nine slots and the eye.
     */
    private static final int RING_SIZE = EYE_INDEX + 1;

    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(PrincipiaMagica.loc("principia_magica"));

    public static final KeyMapping KEY = new KeyMapping(
            "key.principiamagica.sight_eye",
            InputConstants.Type.KEYSYM,
            GLFW.GLFW_KEY_0,
            CATEGORY
    );

    private static boolean selected;

    private EyeSlot() {
    }

    /**
     * @return true while the eye is selected, which needs the Sight.
     */
    public static boolean isSelected() {
        return selected && ClientSight.isActive();
    }

    /**
     * Leaves the eye without changing the vanilla selection. Called when the Sight ends or the client logs out.
     */
    public static void reset() {
        selected = false;
    }

    public static void onRegisterKeyMappings(RegisterKeyMappingsEvent event) {
        event.registerCategory(CATEGORY);
        event.register(KEY);
    }

    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        boolean usable = ClientSight.isActive() && player != null && !player.isSpectator();
        if (!usable) {
            selected = false;
        }

        while (KEY.consumeClick()) {
            if (usable && minecraft.screen == null) {
                selected = !selected;
            }
        }
    }

    /**
     * A hotbar key leaves the eye, the vanilla selection changes with the key as usual. Every key action passes here, the screens included,
     * so only the game counts.
     */
    public static void onKeyInput(InputEvent.Key event) {
        if (event.getAction() != GLFW.GLFW_PRESS || !isSelected() || Minecraft.getInstance().screen != null) {
            return;
        }

        for (KeyMapping hotbarKey : Minecraft.getInstance().options.keyHotbarSlots) {
            if (hotbarKey.matches(event.getKeyEvent())) {
                selected = false;
                return;
            }
        }
    }

    /**
     * Suppresses attack, use and pick-block while the eye is selected. Runs first, so no other listener acts on the click.
     */
    public static void onInteractionKeyMapping(InputEvent.InteractionKeyMappingTriggered event) {
        if (!isSelected()) {
            return;
        }
        if (event.isAttack() || event.isUseItem() || event.isPickBlock()) {
            event.setCanceled(true);
            event.setSwingHand(false);
        }
    }

    /**
     * Scrolling. Out of the slots, the wheel moves the vanilla selection as usual, and only the step onto or off the eye is taken here. The
     * ring of the hotbar with the eye is nine slots and the eye, so one step from slot 9 forward reaches the eye, and one step from slot 1 backward
     * reaches the eye. The same step from the eye goes to slot 1 forward and to slot 9 backward.
     */
    public static void onMouseScrolling(InputEvent.MouseScrollingEvent event) {
        if (event.isCanceled()) {
            return;
        }

        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || minecraft.level == null || minecraft.screen != null || !ClientSight.isActive() || player.isSpectator()) {
            return;
        }

        boolean eyeSelected = selected;
        if (!eyeSelected && !ClientConfig.SIGHT_EYE_SCROLL_SLOT.get()) {
            return;
        }

        // The same discrete steps as the vanilla wheel, so a touchpad scrolls at the same pace
        int wheel = event.getAccumulatedScrollY() != 0 ? event.getAccumulatedScrollY() : -event.getAccumulatedScrollX();
        if (wheel == 0) {
            return;
        }

        // The same step as the vanilla selection: scrolling up moves to the previous slot
        int step = Integer.signum(wheel);
        Inventory inventory = player.getInventory();
        int current = eyeSelected ? EYE_INDEX : inventory.getSelectedSlot();
        int next = Math.floorMod(current - step, RING_SIZE);
        if (!eyeSelected && next != EYE_INDEX) {
            return;
        }

        event.setCanceled(true);
        if (next == EYE_INDEX) {
            selected = true;
        } else {
            selected = false;
            inventory.setSelectedSlot(next);
        }
    }
}
