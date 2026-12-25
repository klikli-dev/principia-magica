// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica;

import net.neoforged.neoforge.common.ModConfigSpec;

public class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    /**
     * The most blocks a workshop part may be from its board, measured in each direction. Parts further away cannot be linked.
     */
    public static final ModConfigSpec.IntValue WORKSHOP_PART_RANGE = BUILDER
            .comment("The most blocks a workshop part (such as a tablet shelf) may be from its order board to be linked to it.")
            .defineInRange("workshopPartRange", 32, 1, 128);

    /**
     * Whether the player who placed an order is told in chat when it is done, or when it gets stuck, and told of both at the next login if they were
     * offline. Standing stock orders never report.
     */
    public static final ModConfigSpec.BooleanValue ORDER_MESSAGES = BUILDER
            .comment("Whether the player who placed an order is told in chat when it is done or stuck, and at the next login if they were offline.")
            .define("orderMessages", true);

    public static final ModConfigSpec SPEC = BUILDER.build();
}
