// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Client-only options of the information shown for the libation blocks. Registered from the client entry point.
 * <p>
 * The stylus panel is not optional: it shows whenever a stylus is held.
 */
public class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    /**
     * Shows the information of the libation block under the crosshair in the HUD. Jade's generic fluid and item rows that the HUD covers
     * are hidden while it is on.
     */
    public static final ModConfigSpec.BooleanValue BLOCK_HUD = BUILDER
            .comment("Show the information of a libation block under the crosshair in the HUD.")
            .translation("config.principiamagica.block_hud")
            .define("blockHud", true);

    /**
     * Shows the same information in Jade's tooltip. Jade's generic fluid and item rows that it covers are hidden while it is on.
     */
    public static final ModConfigSpec.BooleanValue JADE_INFO = BUILDER
            .comment("Show the information of a libation block in the Jade tooltip, the same rows as the HUD.")
            .translation("config.principiamagica.jade_info")
            .define("jadeInfo", false);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {
    }
}
