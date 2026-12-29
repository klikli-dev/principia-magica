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

    /**
     * A typed text names an amount clamped to the range from the minimum to the maximum, and an empty text names none. A pause commits only a number
     * in the range: an empty text, or one below or above the range, waits for a commit that is forced.
     */
    public static void amountFieldTypedRange(GameTestHelper helper) {
        int max = 64;
        helper.assertTrue(AmountField.typed("", 1, max).isEmpty(), "An empty text should name no amount");
        helper.assertTrue(AmountField.typed("8", 1, max).getAsInt() == 8, "A typed number should be its amount");
        helper.assertTrue(AmountField.typed("0", 1, max).getAsInt() == 1, "A typed zero should take the minimum");
        helper.assertTrue(AmountField.typed("99", 1, max).getAsInt() == max, "A typed number above the maximum should take the maximum");
        helper.assertTrue(AmountField.typed("08", 0, max).getAsInt() == 8, "A typed number with a leading zero should be its amount");
        helper.assertTrue(AmountField.clamp(10_000_000_000L, 0, max) == max, "A long amount should clamp to the maximum");
        helper.assertTrue(AmountField.stepped(1, -AmountField.LARGE_STEP, 1, max) == 1, "A step down should stop at the minimum");
        helper.assertTrue(AmountField.stepped(1, -AmountField.SMALL_STEP, 0, max) == 0, "A step down should reach zero when the minimum is zero");
        helper.assertTrue(AmountField.stepped(60, AmountField.LARGE_STEP, 1, max) == max, "A large step should stop at the maximum");
        helper.assertTrue(!AmountField.pauseCommits("", 1, max), "A pause should not commit an empty text");
        helper.assertTrue(!AmountField.pauseCommits("0", 1, max), "A pause should not commit a number below the minimum");
        helper.assertTrue(!AmountField.pauseCommits("99", 1, max), "A pause should not commit a number above the maximum");
        helper.assertTrue(AmountField.pauseCommits("8", 1, max), "A pause should commit a number in range");
        helper.assertTrue(AmountField.pauseCommits("1", 1, max) && AmountField.pauseCommits("64", 1, max), "The bounds of the range are in range");
        helper.succeed();
    }
}
