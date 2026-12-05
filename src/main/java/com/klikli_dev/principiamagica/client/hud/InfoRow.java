// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.hud;

import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * One line of an information panel. The panels of the crosshair HUD and the Jade tooltip are both drawn from the same rows, so the
 * two always show the same content.
 * <p>
 * A row has a text, a text color, optionally an item icon in front of the text, a marker square in front of that, and optionally a
 * bar below the line.
 *
 * @param text        the text of the line.
 * @param color       the ARGB color of the text.
 * @param item        the item icon in front of the text, empty for none.
 * @param marker      the ARGB color of a square in front of the line, zero for none.
 * @param barFraction the fill of the bar below the line in [0, 1], negative for no bar.
 * @param barColor    the ARGB color of the fill of the bar.
 */
public record InfoRow(Component text, int color, ItemStack item, int marker, float barFraction, int barColor) {

    public static final int TEXT_COLOR = 0xFFFFFFFF;
    public static final int NEUTRAL_COLOR = 0xFFAAAAAA;
    public static final int PROBLEM_COLOR = 0xFFFF5555;
    public static final float NO_BAR = -1.0F;

    /**
     * @return a white line without icon, marker or bar.
     */
    public static InfoRow plain(Component text) {
        return colored(text, TEXT_COLOR);
    }

    /**
     * @return a line of the given color without icon, marker or bar.
     */
    public static InfoRow colored(Component text, int color) {
        return new InfoRow(text, color, ItemStack.EMPTY, 0, NO_BAR, 0);
    }

    /**
     * @return a white line with the item icon in front of the text.
     */
    public static InfoRow withItem(ItemStack item, Component text) {
        return new InfoRow(text, TEXT_COLOR, item, 0, NO_BAR, 0);
    }

    /**
     * @return a line of the given color with the item icon in front of the text.
     */
    public static InfoRow withItem(ItemStack item, Component text, int color) {
        return new InfoRow(text, color, item, 0, NO_BAR, 0);
    }

    /**
     * @return a white line with a bar below it, filled to the fraction in the bar color.
     */
    public static InfoRow withBar(Component text, float fraction, int barColor) {
        return new InfoRow(text, TEXT_COLOR, ItemStack.EMPTY, 0, Mth.clamp(fraction, 0.0F, 1.0F), barColor);
    }

    /**
     * @return a copy of this row with a marker square in front of it.
     */
    public InfoRow marked(int markerColor) {
        return new InfoRow(this.text, this.color, this.item, markerColor, this.barFraction, this.barColor);
    }

    public boolean hasItem() {
        return !this.item.isEmpty();
    }

    public boolean hasBar() {
        return this.barFraction >= 0.0F;
    }
}
