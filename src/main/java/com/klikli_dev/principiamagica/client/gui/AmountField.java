// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

/**
 * A number field for an amount, for any screen that sets one. The field takes digits only, up to as many digits as the maximum has.
 * <ul>
 *     <li>Typing sets the amount when the field loses focus, or on Enter.</li>
 *     <li>The mouse wheel over the field changes the amount by {@link #SMALL_STEP}, or by {@link #LARGE_STEP} while Shift is held.</li>
 * </ul>
 * Every change of the amount is passed to the commit callback once, so the screen can send it. The amount is clamped to zero and the maximum.
 */
public final class AmountField extends EditBox {

    /**
     * The amount a wheel step changes by.
     */
    public static final int SMALL_STEP = 1;
    /**
     * The amount a wheel step changes by while Shift is held.
     */
    public static final int LARGE_STEP = 16;

    private final int max;
    private final IntConsumer onCommit;
    private int amount;

    /**
     * @param x        the left edge
     * @param y        the top edge
     * @param width    the width
     * @param height   the height
     * @param max      the largest amount, which also sets how many digits the field takes
     * @param amount   the amount shown at first, clamped to the range
     * @param message  the field's narration text
     * @param onCommit receives each new amount, once per change
     */
    public AmountField(int x, int y, int width, int height, int max, int amount, Component message, IntConsumer onCommit) {
        super(Minecraft.getInstance().font, x, y, width, height, message);
        this.max = max;
        this.onCommit = onCommit;
        int digits = Integer.toString(max).length();
        this.setFilter(text -> text.isEmpty() || text.matches("\\d{1," + digits + "}"));
        this.setMaxLength(digits);
        this.amount = clamp(amount, max);
        this.setValue(Integer.toString(this.amount));
    }

    /**
     * @return the amount the field holds, as last committed or stepped
     */
    public int amount() {
        return this.amount;
    }

    /**
     * @return the amount clamped to the range from zero to the maximum
     */
    public static int clamp(int amount, int max) {
        return Math.max(0, Math.min(max, amount));
    }

    /**
     * @return the amount after a step of the delta, clamped to the range from zero to the maximum
     */
    public static int stepped(int amount, int delta, int max) {
        return clamp(amount + delta, max);
    }

    /**
     * A wheel over the field steps the amount: up adds, down takes away, and Shift takes the large step.
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }

        int step = Minecraft.getInstance().hasShiftDown() ? LARGE_STEP : SMALL_STEP;
        this.change(stepped(this.amount, scrollY > 0 ? step : -step, this.max));
        return true;
    }

    /**
     * Enter sets the typed amount and leaves the field.
     */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
            this.setFocused(false);
            return true;
        }

        return super.keyPressed(event);
    }

    /**
     * Leaving the field sets the typed amount.
     */
    @Override
    public void setFocused(boolean focused) {
        boolean leaving = this.isFocused() && !focused;
        super.setFocused(focused);
        if (leaving) {
            String text = this.getValue();
            this.change(text.isEmpty() ? 0 : clamp(Integer.parseInt(text), this.max));
        }
    }

    /**
     * Shows the new amount, and passes it on if it differs from the amount the field held.
     */
    private void change(int next) {
        this.setValue(Integer.toString(next));
        if (next != this.amount) {
            this.amount = next;
            this.onCommit.accept(next);
        }
    }
}
