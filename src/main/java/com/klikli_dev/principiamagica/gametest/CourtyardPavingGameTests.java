// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.gametest;

import com.klikli_dev.principiamagica.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

/**
 * Game tests for the courtyard paving: a decorative cube of the workshop's courtyard.
 */
public final class CourtyardPavingGameTests {

    private static final BlockPos PAVING = new BlockPos(2, 2, 2);

    private CourtyardPavingGameTests() {
    }

    /**
     * The paving is a plain cube, so it blocks light and walking as any stone does.
     */
    public static void courtyardPavingIsAFullCube(GameTestHelper helper) {
        helper.setBlock(PAVING, BlockRegistry.COURTYARD_PAVING.get());
        helper.assertTrue(helper.getBlockState(PAVING).isCollisionShapeFullBlock(helper.getLevel(), helper.absolutePos(PAVING)),
                "The courtyard paving is a full cube");
        helper.succeed();
    }
}
