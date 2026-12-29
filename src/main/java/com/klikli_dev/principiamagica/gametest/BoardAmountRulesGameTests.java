// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.Order;
import com.klikli_dev.principiamagica.content.golem.workshop.StockTarget;
import com.klikli_dev.principiamagica.content.golem.workshop.board.client.AmountRules;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Gametests of the order board's amount rules: a typed text names an amount clamped to the range the server accepts, an empty or non-numeric text
 * names none, and a wheel step is clamped the same way.
 */
public class BoardAmountRulesGameTests {

    /**
     * The typed text is an amount from zero to the maximum; an empty or non-numeric text is no amount at all, so committing it sends nothing.
     */
    public static void typedAmountIsClampedAndEmptyIsNoAmount(GameTestHelper helper) {
        int max = StockTarget.MAX_AMOUNT;
        helper.assertTrue(AmountRules.amountOf("", max).isEmpty(), "An empty text is no amount");
        helper.assertTrue(AmountRules.amountOf("abc", max).isEmpty(), "A text that is not a number is no amount");
        helper.assertTrue(AmountRules.amountOf(" 12 ", max).getAsInt() == 12, "A number is read, with spaces around it");
        helper.assertTrue(AmountRules.amountOf("0", max).getAsInt() == 0, "Zero is an amount: it removes a target");
        helper.assertTrue(AmountRules.amountOf("99999", max).getAsInt() == max, "An amount above the maximum is clamped to it");
        helper.assertTrue(AmountRules.amountOf("12345678901234", max).isEmpty(), "A number with too many digits is no amount");
        helper.succeed();
    }

    /**
     * The order maximum and the standing maximum are the server's own, so a typed amount the screen accepts is one the server accepts.
     */
    public static void clientAndServerShareTheMaximums(GameTestHelper helper) {
        helper.assertTrue(AmountRules.amountOf(Integer.toString(Order.MAX_AMOUNT), Order.MAX_AMOUNT).getAsInt() == Order.MAX_AMOUNT,
                "The order maximum is accepted");
        helper.assertTrue(AmountRules.stepped(StockTarget.MAX_AMOUNT, 16, StockTarget.MAX_AMOUNT) == StockTarget.MAX_AMOUNT,
                "A wheel step above the standing maximum stops at it");
        helper.assertTrue(AmountRules.stepped(3, -16, StockTarget.MAX_AMOUNT) == 0, "A wheel step below zero stops at zero");
        helper.succeed();
    }
}
