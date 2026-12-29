// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.gui;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.OptionalInt;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/**
 * A number field for an amount, for any screen that sets one. The field takes digits only, up to as many digits as the maximum has. Its amount is
 * clamped to the range from the minimum to the maximum.
 * <ul>
 *     <li>A forced commit sets the amount and shows it: it happens when the field loses focus, on Enter, when the screen commits its fields before a
 *     click elsewhere or before it closes (see {@link AmountInput}). An empty text takes the minimum.</li>
 *     <li>The typing pauses for {@link #PAUSE_TICKS} ticks, and then a number in range is committed by itself, if the screen ticks the field. The
 *     text is not rewritten by a pause, so what is typed stays as typed; an empty or out-of-range text waits for a forced commit.</li>
 *     <li>The mouse wheel over the field steps the typed amount, or the shown one, by {@link #SMALL_STEP}, or by {@link #LARGE_STEP} while Shift is
 *     held, and commits at once.</li>
 * </ul>
 * Every change of the amount is passed to the commit callback once, so the screen can send it. While the screen rebuilds, losing the focus commits
 * nothing: the rebuild takes the focus away and gives it back.
 */
public final class AmountField extends EditBox implements AmountInput {

    /**
     * The amount a wheel step changes by.
     */
    public static final int SMALL_STEP = 1;
    /**
     * The amount a wheel step changes by while Shift is held.
     */
    public static final int LARGE_STEP = 16;
    /**
     * The ticks the typing pauses before a screen that ticks the field commits a number in range.
     */
    public static final int PAUSE_TICKS = 10;

    private final int min;
    private final int max;
    private int smallStep;
    private int largeStep;
    private final BooleanSupplier rebuilding;
    private final IntConsumer onCommit;
    /**
     * The amount the field committed last.
     */
    private int amount;
    /**
     * The text the field last committed, so the text differs from it while the typing is not committed.
     */
    private String written;
    /**
     * The text at the last tick, and the tick it first had that text, for the pause.
     */
    private String seen;
    private long seenSince;

    /**
     * @param x          the left edge
     * @param y          the top edge
     * @param width      the width
     * @param height     the height
     * @param min        the smallest amount, which an empty committed text takes
     * @param max        the largest amount, which also sets how many digits the field takes
     * @param amount     the amount shown at first, clamped to the range
     * @param message    the field's narration text
     * @param rebuilding whether the screen is rebuilding, when a focus loss is not the player's
     * @param onCommit   receives each new amount, once per change
     */
    public AmountField(int x, int y, int width, int height, int min, int max, int amount, Component message, BooleanSupplier rebuilding,
                       IntConsumer onCommit) {
        super(Minecraft.getInstance().font, x, y, width, height, message);
        this.min = min;
        this.max = max;
        this.smallStep = SMALL_STEP;
        this.largeStep = LARGE_STEP;
        this.rebuilding = rebuilding;
        this.onCommit = onCommit;
        int digits = Integer.toString(max).length();
        this.setFilter(text -> text.isEmpty() || text.matches("\\d{1," + digits + "}"));
        this.setMaxLength(digits);
        this.amount = clamp(amount, min, max);
        this.setValue(Integer.toString(this.amount));
        this.written = this.getValue();
        this.seen = this.written;
    }

    /**
     * Configures the mouse-wheel step sizes (default 1 and 16).
     */
    public AmountField withStep(int small, int large) {
        this.smallStep = Math.max(1, small);
        this.largeStep = Math.max(this.smallStep, large);
        return this;
    }

    /**
     * Updates the displayed and stored amount from server state without firing {@link #onCommit}.
     */
    public void setAmountSilently(int value) {
        int clamped = clamp(value, this.min, this.max);
        this.amount = clamped;
        this.written = Integer.toString(clamped);
        this.seen = this.written;
        this.setValue(this.written);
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
        return clamp(amount, 0, max);
    }

    /**
     * @return the amount clamped to the range from the minimum to the maximum
     */
    public static int clamp(long amount, int min, int max) {
        return (int) Math.max(min, Math.min(max, amount));
    }

    /**
     * @return the amount after a step of the delta, clamped to the range from zero to the maximum
     */
    public static int stepped(int amount, int delta, int max) {
        return stepped(amount, delta, 0, max);
    }

    /**
     * @return the amount after a step of the delta, clamped to the range from the minimum to the maximum
     */
    public static int stepped(int amount, int delta, int min, int max) {
        return clamp((long) amount + delta, min, max);
    }

    /**
     * @return the amount the text names, clamped to the range; empty if the text is empty
     */
    public static OptionalInt typed(String text, int min, int max) {
        if (text.isEmpty()) {
            return OptionalInt.empty();
        }

        return OptionalInt.of(clamp(Long.parseLong(text), min, max));
    }

    /**
     * @return whether a pause may commit the text: it is a number within the range. An empty text, or a number out of the range, waits for a forced
     * commit, which takes the minimum or the maximum.
     */
    public static boolean pauseCommits(String text, int min, int max) {
        if (text.isEmpty()) {
            return false;
        }

        long typed = Long.parseLong(text);
        return typed >= min && typed <= max;
    }

    /**
     * A wheel over the field steps the amount, from the typed text if there is one: up adds, down takes away, and Shift takes the large step.
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }

        int step = Minecraft.getInstance().hasShiftDown() ? this.largeStep : this.smallStep;
        OptionalInt typed = typed(this.getValue(), this.min, this.max);
        int base = typed.isPresent() ? typed.getAsInt() : this.amount;
        this.setValue(Integer.toString(stepped(base, scrollY > 0 ? step : -step, this.min, this.max)));
        this.commitTyped(true);
        return true;
    }

    /**
     * Enter commits the typed amount and leaves the field.
     */
    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_NUMPADENTER) {
            this.commitPending();
            this.setFocused(false);
            return true;
        }

        return super.keyPressed(event);
    }

    /**
     * Leaving the field commits the typed amount, unless the screen is rebuilding.
     */
    @Override
    public void setFocused(boolean focused) {
        boolean leaving = this.isFocused() && !focused;
        super.setFocused(focused);
        if (leaving && !this.rebuilding.getAsBoolean()) {
            this.commitPending();
        }
    }

    @Override
    public void commitPending() {
        this.commitTyped(true);
    }

    @Override
    public void tick(long ticks) {
        String text = this.getValue();
        if (!text.equals(this.seen)) {
            this.seen = text;
            this.seenSince = ticks;
        } else if (this.pending() && ticks - this.seenSince >= PAUSE_TICKS) {
            this.commitTyped(false);
        }
    }

    /**
     * @return whether the typed text differs from the last committed/synced value
     */
    public boolean isPending() {
        return this.pending();
    }

    /**
     * @return whether the typed text is not committed yet
     */
    private boolean pending() {
        return !this.getValue().equals(this.written);
    }

    /**
     * Commits the typed text. A forced commit takes an empty text as the minimum, clamps the number, and shows the amount it commits. A pause
     * commits only a number in range, and shows nothing: the text stays as typed.
     *
     * @param force whether this is a forced commit rather than the pause
     */
    private void commitTyped(boolean force) {
        String text = this.getValue();
        if (!force && !pauseCommits(text, this.min, this.max)) {
            return;
        }

        long typed = text.isEmpty() ? this.min : Long.parseLong(text);
        int next = clamp(typed, this.min, this.max);
        if (force) {
            this.setValue(Integer.toString(next));
        }
        this.written = this.getValue();
        if (next != this.amount) {
            this.amount = next;
            this.onCommit.accept(next);
        }
    }
}
