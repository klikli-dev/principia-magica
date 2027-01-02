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
    public static final ModConfigSpec.IntValue WORKSHOP_PART_RANGE;

    /**
     * Whether a golem carries a complete order to its player. Off: the order waits in its record for pickup, at the workshop's pickup chest, as before the
     * couriers.
     */
    public static final ModConfigSpec.BooleanValue COURIERS;

    /**
     * Whether golems craft missing intermediates of an order in steps, through archives and work mats, see the productions of the workshop.
     */
    public static final ModConfigSpec.BooleanValue MULTI_STEP_CRAFTING;

    /**
     * Whether golems are protected from untargeted entity wipes (such as broad /kill selectors or direct kill() calls) unless specifically targeted.
     */
    public static final ModConfigSpec.BooleanValue PROTECT_GOLEMS_FROM_WIPES;

    public static final ModConfigSpec SPEC;

    static {
        BUILDER.comment("Golem workshop and protection settings.")
                .translation("config.principiamagica.golems")
                .push("golems");

        WORKSHOP_PART_RANGE = BUILDER
                .comment("The most blocks a workshop part (such as a tablet shelf) may be from its order board to be linked to it.")
                .translation("config.principiamagica.golems.workshopPartRange")
                .defineInRange("workshopPartRange", 32, 1, 128);

        COURIERS = BUILDER
                .comment("Whether a golem carries a complete order to its player. Off: the order waits for pickup at the workshop's pickup chest.")
                .translation("config.principiamagica.golems.couriers")
                .define("couriers", true);

        MULTI_STEP_CRAFTING = BUILDER
                .comment("Whether golems of a workshop with an archive and a work mat craft the missing items of an order in several steps.",
                        "Off: orders are crafted in one step, and running multi-step orders return their items to the storage.")
                .translation("config.principiamagica.golems.multiStepCrafting")
                .define("multiStepCrafting", true);

        PROTECT_GOLEMS_FROM_WIPES = BUILDER
                .comment("Whether golems are spared from untargeted entity wipes (such as /kill @e[type=!player] or lag-clearing kill() calls).",
                        "Golems can still be removed when specifically targeted (e.g. type=principiamagica:golem, UUID, @n / limit=1, name=, tag=, nbt=), or by normal damage.")
                .translation("config.principiamagica.golems.protectGolemsFromWipes")
                .define("protectGolemsFromWipes", true);

        BUILDER.pop();

        SPEC = BUILDER.build();
    }

    private Config() {
    }
}
