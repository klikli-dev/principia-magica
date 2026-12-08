// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica;

import com.klikli_dev.principiamagica.content.sight.client.EyeSlotPlacement;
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

    /**
     * Lets the scroll wheel reach the eye slot of the Sight, past slot 9 forward and before slot 1 backward. Off, the eye is only reached with
     * its key, and the wheel keeps the nine slots of the hotbar.
     */
    public static final ModConfigSpec.BooleanValue SIGHT_EYE_SCROLL_SLOT = BUILDER
            .comment("Scroll past the last hotbar slot to reach the eye slot of the Sight. Off, the eye is only reached with its key.")
            .translation("config.principiamagica.sight_eye_scroll_slot")
            .define("sightEyeScrollSlot", true);

    /**
     * Where the eye slot of the Sight sits on container screens. The hotbar anchors put it beside the hotbar and flip to the other side when it
     * would leave the screen. Custom puts it at {@link #EYE_SLOT_X} and {@link #EYE_SLOT_Y}.
     */
    public static final ModConfigSpec.EnumValue<EyeSlotPlacement.Anchor> EYE_SLOT_ANCHOR = BUILDER
            .comment("Where the Sight eye slot sits on container screens: beside the hotbar on the right or the left, or at a custom position.")
            .translation("config.principiamagica.eye_slot_anchor")
            .defineEnum("eyeSlotAnchor", EyeSlotPlacement.Anchor.HOTBAR_RIGHT);

    /**
     * Custom eye slot position, from the left edge of the container screen. Only used with the custom anchor.
     */
    public static final ModConfigSpec.IntValue EYE_SLOT_X = BUILDER
            .comment("Custom Sight eye slot position: pixels from the left edge of the container screen. Only used with the custom anchor.")
            .translation("config.principiamagica.eye_slot_x")
            .defineInRange("eyeSlotX", -24, -1024, 1024);

    /**
     * Custom eye slot position, from the top edge of the container screen. Only used with the custom anchor.
     */
    public static final ModConfigSpec.IntValue EYE_SLOT_Y = BUILDER
            .comment("Custom Sight eye slot position: pixels from the top edge of the container screen. Only used with the custom anchor.")
            .translation("config.principiamagica.eye_slot_y")
            .defineInRange("eyeSlotY", 0, -1024, 1024);

    /**
     * How far around the player the Sight scans for suspicious blocks to glint through cover. Zero turns the glint off.
     */
    public static final ModConfigSpec.IntValue SIGHT_GLINT_RADIUS = BUILDER
            .comment("Blocks around the player that the Sight scans for suspicious blocks to glint through cover. Zero turns the glint off.")
            .translation("config.principiamagica.sight_glint_radius")
            .defineInRange("sightGlintRadius", 8, 0, 16);

    /**
     * Blocks the glint scan checks each tick. Higher finds glints sooner, and costs more in each tick.
     */
    public static final ModConfigSpec.IntValue SIGHT_GLINT_BUDGET = BUILDER
            .comment("Blocks the Sight checks each tick when it scans for glints. A higher budget finds them sooner, and costs more each tick.")
            .translation("config.principiamagica.sight_glint_budget")
            .defineInRange("sightGlintBudget", 256, 32, 4096);

    /**
     * Shows a brief ring of glints around the Seeking Scarab while its owner cannot see it, for example behind a wall. Only the owner sees it.
     */
    public static final ModConfigSpec.BooleanValue SCARAB_LINE_OF_SIGHT_HALO = BUILDER
            .comment("Show a brief ring of glints around the Seeking Scarab while you cannot see it, for example behind a wall. Only its owner sees it.")
            .translation("config.principiamagica.scarab_line_of_sight_halo")
            .define("scarabLineOfSightHalo", true);

    /**
     * Set once the Scribe's Desk tutorial has opened for the first time, so it opens automatically only once.
     */
    public static final ModConfigSpec.BooleanValue SCRIBES_DESK_TUTORIAL_SEEN = BUILDER
            .comment("Set once the Scribe's Desk tutorial has been shown. It opens automatically the first time a desk is opened.")
            .translation("config.principiamagica.scribes_desk_tutorial_seen")
            .define("scribesDeskTutorialSeen", false);

    public static final ModConfigSpec SPEC = BUILDER.build();

    private ClientConfig() {
    }
}
