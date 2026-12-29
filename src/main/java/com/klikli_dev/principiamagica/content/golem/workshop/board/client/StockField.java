// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import com.klikli_dev.principiamagica.client.gui.AmountInput;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;

import java.util.OptionalInt;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;

/**
 * The amount field of a stock target on the Stock tab. Typing does not send anything: the typed amount is sent once it is committed, which happens on Enter, when
 * the field loses the focus, or a short pause after the mouse wheel stepped it. Then the amount goes to {@link #onCommit}, once.
 * <ul>
 *     <li>An empty text is not an amount: committing it shows the amount the field showed before, and sends nothing.</li>
 *     <li>The field shows the amount the server holds, see {@link #show}, unless the player has typed something not committed yet, which stays.</li>
 *     <li>The mouse wheel steps the amount by one, or by sixteen with Shift, and commits {@link #WHEEL_PAUSE_TICKS} ticks after the last step.</li>
 * </ul>
 * A rebuild of the board clears the focus, but that is not a leaving of the field: the focus loss commits nothing while the board rebuilds. A screen
 * commits the typed amount of the field before a click elsewhere and before it closes, see {@link AmountInput}.
 */
final class StockField extends EditBox implements AmountInput {

    /**
     * The ticks the field waits after the last wheel step before it commits.
     */
    static final int WHEEL_PAUSE_TICKS = 10;
    /**
     * The step of a wheel turn with Shift held.
     */
    static final int LARGE_STEP = 16;

    private final int max;
    private final BooleanSupplier rebuilding;
    private final IntConsumer onCommit;
    /**
     * The amount the server holds, as last shown.
     */
    private int shown;
    /**
     * The text the field was last written to, so the typed text is the text that differs from it.
     */
    private String written = "";
    /**
     * The tick at which a wheel step commits, or -1 for none.
     */
    private long wheelCommitAt = -1;
    private long clock;

    /**
     * @param font       the font of the field
     * @param x          the left edge
     * @param y          the top edge
     * @param width      the width
     * @param height     the height
     * @param message    the narration text
     * @param max        the largest amount, which also sets how many digits the field takes
     * @param shown      the amount shown at first
     * @param rebuilding whether the board is rebuilding, when a focus loss is not the player's
     * @param onCommit   receives each committed amount, clamped to the range
     */
    StockField(Font font, int x, int y, int width, int height, Component message, int max, int shown, BooleanSupplier rebuilding,
                  IntConsumer onCommit) {
        super(font, x, y, width, height, message);
        this.max = max;
        this.rebuilding = rebuilding;
        this.onCommit = onCommit;
        int digits = Integer.toString(max).length();
        this.setFilter(text -> text.isEmpty() || text.matches("\\d{1," + digits + "}"));
        this.setMaxLength(digits);
        this.shown = shown;
        this.write(Integer.toString(shown));
    }

    /**
     * @return true if the player has typed an amount that is not committed yet
     */
    boolean pending() {
        return !this.getValue().equals(this.written);
    }

    /**
     * Shows the amount the server holds. A typed amount that is not committed yet stays in the field.
     *
     * @param amount the amount the server holds now
     */
    void show(int amount) {
        this.shown = amount;
        if (!this.pending()) {
            this.write(Integer.toString(amount));
        }
    }

    /**
     * Commits the typed amount, if there is one: an empty text shows the amount shown before and sends nothing, a number is clamped and passed on.
     */
    @Override
    public void commitPending() {
        this.wheelCommitAt = -1;
        if (!this.pending()) {
            return;
        }

        OptionalInt typed = AmountRules.amountOf(this.getValue(), this.max);
        if (typed.isEmpty()) {
            this.write(Integer.toString(this.shown));
            return;
        }

        this.write(Integer.toString(typed.getAsInt()));
        this.onCommit.accept(typed.getAsInt());
    }

    /**
     * Runs the pause after a wheel step: commits when it is over. Called once per client tick.
     *
     * @param ticks the client's tick count
     */
    @Override
    public void tick(long ticks) {
        this.clock = ticks;
        if (this.wheelCommitAt >= 0 && ticks >= this.wheelCommitAt) {
            this.commitPending();
        }
    }

    private void write(String text) {
        this.written = text;
        this.setValue(text);
    }

    /**
     * A wheel turn over the field steps the typed or shown amount, and starts the pause before it commits.
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (scrollY == 0 || !this.isMouseOver(mouseX, mouseY)) {
            return false;
        }

        int step = Minecraft.getInstance().hasShiftDown() ? LARGE_STEP : 1;
        OptionalInt from = AmountRules.amountOf(this.getValue(), this.max);
        int base = from.isPresent() ? from.getAsInt() : this.shown;
        this.setValue(Integer.toString(AmountRules.stepped(base, scrollY > 0 ? step : -step, this.max)));
        this.wheelCommitAt = this.clock + WHEEL_PAUSE_TICKS;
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
     * Leaving the field commits the typed amount, unless the board is rebuilding: the rebuild clears the focus and restores it.
     */
    @Override
    public void setFocused(boolean focused) {
        boolean leaving = this.isFocused() && !focused;
        super.setFocused(focused);
        if (leaving && !this.rebuilding.getAsBoolean()) {
            this.commitPending();
        }
    }
}
