// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.client.gui.AmountField;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Checks the step and clamp rules of the amount field, which the seal screen and any other screen with an amount use. The rules are pure, so the
 * tests need no client.
 */
public class AmountFieldGameTests {

    /**
     * A wheel step moves the amount by the small or the large step, and stays within zero and the maximum.
     */
    public static void amountFieldStepsAndClamps(GameTestHelper helper) {
        int max = 4096;
        helper.assertTrue(AmountField.LARGE_STEP > AmountField.SMALL_STEP, "The large step should be bigger than the small step");
        helper.assertTrue(AmountField.stepped(0, -AmountField.SMALL_STEP, max) == 0, "Scrolling down from zero should stay at zero");
        helper.assertTrue(AmountField.stepped(max - 1, AmountField.SMALL_STEP, max) == max, "Scrolling up should stop at the maximum");
        helper.assertTrue(AmountField.stepped(max - 10, AmountField.LARGE_STEP, max) == max, "A large step should stop at the maximum");
        helper.assertTrue(AmountField.stepped(10, AmountField.LARGE_STEP, max) == 10 + AmountField.LARGE_STEP, "A large step should add the large step");
        helper.assertTrue(AmountField.stepped(10, -AmountField.LARGE_STEP, max) == 0, "A large step down should stop at zero");
        helper.assertTrue(AmountField.clamp(-5, max) == 0 && AmountField.clamp(max + 5, max) == max, "Typed amounts should clamp to the range");
        helper.succeed();
    }
}
