// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.sight.client;

import com.klikli_dev.principiamagica.ClientConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.neoforged.neoforge.common.TranslatableEnum;

import java.util.Locale;

/**
 * Where the eye frame sits on a container screen. The anchor and the custom offsets come from {@link ClientConfig}.
 * <p>
 * Drawing, hit testing and the JEI exclusion area all take their rect from {@link #place}, so the frame is clicked where it is drawn and JEI keeps
 * its item list off it.
 */
public final class EyeSlotPlacement {

    /**
     * Side of the eye frame in screen pixels.
     */
    public static final int FRAME_SIZE = 22;

    /**
     * Offset of the 16 pixel interior of a slot from the top left of the frame.
     */
    public static final int INTERIOR_OFFSET = 3;

    /**
     * The container indices of the first and the last hotbar slot of the player's inventory.
     */
    private static final int HOTBAR_FIRST = 0;
    private static final int HOTBAR_LAST = 8;

    /**
     * Where the eye frame goes from the item of the hotbar slot it sits beside: 26 pixels right of the rightmost slot, and 32 left of the first
     * slot. Both leave the same 7 pixel gap to the edge of the hotbar as the eye in the world.
     */
    private static final int BESIDE_RIGHT = 26;
    private static final int BESIDE_LEFT = 32;

    /**
     * Without a hotbar in the menu, the eye goes beside the top left of the GUI.
     */
    private static final int FALLBACK_GAP = 2;

    private EyeSlotPlacement() {
    }

    /**
     * Which side of the screen the eye frame is anchored to.
     * <ul>
     *     <li>{@link #HOTBAR_RIGHT}: right of the hotbar, left of it when the right side would leave the screen.</li>
     *     <li>{@link #HOTBAR_LEFT}: left of the hotbar, right of it when the left side would leave the screen.</li>
     *     <li>{@link #CUSTOM}: at the offsets from the top left of the GUI, see {@link ClientConfig#EYE_SLOT_X} and {@link ClientConfig#EYE_SLOT_Y}.</li>
     * </ul>
     */
    public enum Anchor implements TranslatableEnum {
        HOTBAR_RIGHT,
        HOTBAR_LEFT,
        CUSTOM;

        @Override
        public Component getTranslatedName() {
            return Component.translatable("config.principiamagica.eye_slot_anchor." + this.name().toLowerCase(Locale.ROOT));
        }
    }

    /**
     * The top left corner of the eye frame, in screen coordinates.
     */
    public record Place(int x, int y) {
    }

    /**
     * The frame rect of the eye on the given screen, from the configured anchor. Always kept inside the screen.
     */
    public static Place place(AbstractContainerScreen<?> screen) {
        Anchor anchor = ClientConfig.EYE_SLOT_ANCHOR.get();
        if (anchor == Anchor.CUSTOM) {
            return clamp(screen, screen.leftPos + ClientConfig.EYE_SLOT_X.get(), screen.topPos + ClientConfig.EYE_SLOT_Y.get());
        }

        Slot first = null;
        Slot last = null;
        Player player = Minecraft.getInstance().player;
        if (player != null) {
            AbstractContainerMenu menu = screen.getMenu();
            for (Slot slot : menu.slots) {
                if (slot.container == player.getInventory()) {
                    if (slot.getContainerSlot() == HOTBAR_FIRST) {
                        first = slot;
                    } else if (slot.getContainerSlot() == HOTBAR_LAST) {
                        last = slot;
                    }
                }
            }
        }
        if (first == null || last == null) {
            return clamp(screen, screen.leftPos - FALLBACK_GAP - FRAME_SIZE, screen.topPos);
        }

        int y = screen.topPos + last.y - INTERIOR_OFFSET;
        int rightX = screen.leftPos + last.x + BESIDE_RIGHT;
        int leftX = screen.leftPos + first.x - BESIDE_LEFT;
        if (anchor == Anchor.HOTBAR_LEFT) {
            return clamp(screen, leftX < 0 ? rightX : leftX, y);
        }
        return clamp(screen, rightX + FRAME_SIZE > screen.width ? leftX : rightX, y);
    }

    private static Place clamp(AbstractContainerScreen<?> screen, int x, int y) {
        return new Place(Math.clamp(x, 0, screen.width - FRAME_SIZE), Math.clamp(y, 0, screen.height - FRAME_SIZE));
    }
}
