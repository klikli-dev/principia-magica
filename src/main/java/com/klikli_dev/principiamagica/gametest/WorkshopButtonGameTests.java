// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.content.golem.workshop.board.OrderBoardButtonGate;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Gametests of the rule for the order board's recipe button, see {@link OrderBoardButtonGate}: the button shows only while a bound board is held, and is
 * disabled only when the held board's own snapshot says the workshop cannot make the item.
 */
public final class WorkshopButtonGameTests {

    private WorkshopButtonGameTests() {
    }

    /**
     * Without a held board the button is hidden, whatever the snapshot says. With one, an unknown or craftable answer enables it, and only a known
     * refusal disables it.
     */
    public static void buttonShownOnlyWhileHeldAndDisabledOnlyOnARefusal(GameTestHelper helper) {
        helper.assertTrue(OrderBoardButtonGate.of(false, false, false) == OrderBoardButtonGate.Shown.HIDDEN,
                "Nothing held hides the button");
        helper.assertTrue(OrderBoardButtonGate.of(false, true, false) == OrderBoardButtonGate.Shown.HIDDEN,
                "Nothing held hides the button even for a refused item");
        helper.assertTrue(OrderBoardButtonGate.of(true, false, false) == OrderBoardButtonGate.Shown.ENABLED,
                "An unknown answer leaves the button enabled");
        helper.assertTrue(OrderBoardButtonGate.of(true, true, true) == OrderBoardButtonGate.Shown.ENABLED,
                "A craftable item keeps the button enabled");
        helper.assertTrue(OrderBoardButtonGate.of(true, true, false) == OrderBoardButtonGate.Shown.CANNOT_MAKE,
                "A refusal of the held board disables the button");
        helper.succeed();
    }
}
