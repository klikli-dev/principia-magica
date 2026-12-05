// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Starts a light-dependent test only once the light above its cell reads the expected value.
 * <p>
 * Light is not computed in the server tick. The light engine of the server runs its updates on a background executor after a block
 * changes (see {@code ThreadedLevelLightEngine#tryScheduleUpdate}), so right after a test places a light source or an enclosure the cell
 * still reads the light of before. A test that started its machine in that window ran it on light that was not there. This waits, a tick at
 * a time, until the cell reads the expected light, and fails with the value it read if it never does.
 */
final class LightSettle {

    /**
     * Ticks to wait for the light to settle before the test fails. The light usually settles within a tick, but the light tasks of a chunk
     * are queued by the chunk task dispatcher, which can starve them for hundreds of ticks while the server loads other chunks (a run
     * with a 200 tick budget saw the light still stale at the end of it). The registered tick limit of a light-dependent test includes this budget.
     */
    static final int MAX_WAIT_TICKS = 1200;

    private LightSettle() {
    }

    /**
     * Runs the setup once the light at the cell reads the expected value.
     *
     * @param cell     the position of the cell whose light the machine reads, relative to the test.
     * @param expected the light the machine must read: 0 in the dark, 15 at full light.
     * @param setup    starts the test, runs in the tick the light has settled.
     */
    static void then(GameTestHelper helper, BlockPos cell, int expected, Runnable setup) {
        await(helper, cell, expected, setup, 0);
    }

    private static void await(GameTestHelper helper, BlockPos cell, int expected, Runnable setup, int waited) {
        int light = helper.getLevel().getMaxLocalRawBrightness(helper.absolutePos(cell));
        if (light == expected) {
            setup.run();
            return;
        }
        if (waited >= MAX_WAIT_TICKS) {
            // Pending light work says the engine is still behind; none pending means the light really is that value.
            helper.fail("The light at " + cell + " should settle to " + expected + " but reads " + light + " after " + waited
                    + " ticks, light work pending: " + helper.getLevel().getChunkSource().getLightEngine().hasLightWork());
            return;
        }
        helper.runAfterDelay(1, () -> await(helper, cell, expected, setup, waited + 1));
    }
}
