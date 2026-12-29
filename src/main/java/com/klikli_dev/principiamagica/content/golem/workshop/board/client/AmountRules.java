// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.board.client;

import java.util.OptionalInt;

/**
 * The rules of the order board's amount fields, as plain functions: no client classes, so the gametests can check them on the server. An empty or
 * non-numeric text names no amount; a number is clamped to the range from zero to the maximum, the same range the server accepts.
 */
public final class AmountRules {

    /**
     * The most digits a typed amount may have, so the number never overflows.
     */
    public static final int MAX_DIGITS = 9;

    private AmountRules() {
    }

    /**
     * @param text the text of the field
     * @param max  the largest amount
     * @return the amount the text names, clamped to zero and the maximum; empty if the text is empty or not a number
     */
    public static OptionalInt amountOf(String text, int max) {
        String trimmed = text.trim();
        if (!trimmed.matches("\\d{1," + MAX_DIGITS + "}")) {
            return OptionalInt.empty();
        }

        return OptionalInt.of(clamp(Integer.parseInt(trimmed), max));
    }

    /**
     * @return the amount after a wheel step of the given size, clamped to zero and the maximum
     */
    public static int stepped(int amount, int step, int max) {
        return clamp(amount + step, max);
    }

    /**
     * @return the amount clamped to the range from zero to the maximum
     */
    public static int clamp(int amount, int max) {
        return Math.max(0, Math.min(max, amount));
    }
}
