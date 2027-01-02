// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica;

import com.klikli_dev.principiamagica.content.sight.client.EyeSlotPlacement;
import com.klikli_dev.principiamagica.content.stylus.client.CastingStylusHudLayout;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.TranslatableEnum;

import java.util.Locale;

/**
 * Client-only options organized into configuration sub-pages. Registered from the client entry point.
 * <p>
 * The stylus panel is not optional: it shows whenever a stylus is held.
 */
public class ClientConfig {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    /**
     * Shows the information of libation and golem workshop blocks under the crosshair in the HUD. Jade's generic fluid and item
     * rows that the HUD covers are hidden while it is on.
     */
    public static final ModConfigSpec.BooleanValue BLOCK_HUD;

    /**
     * Shows the same information of libation and golem workshop blocks in Jade's tooltip. Jade's generic fluid and item rows that
     * it covers are hidden while it is on.
     */
    public static final ModConfigSpec.BooleanValue JADE_INFO;

    /**
     * Whether item tooltips list the principles an item dissolves into. Only that generic offering line is
     * controlled: the imbued variant lines, the axiom effect lines and the stored libation line always show.
     */
    public static final ModConfigSpec.EnumValue<PrincipleTooltipMode> SHOW_PRINCIPLE_TOOLTIPS;

    /**
     * Lets the scroll wheel reach the eye slot of the Sight, past slot 9 forward and before slot 1 backward. Off, the eye is only reached with
     * its key, and the wheel keeps the nine slots of the hotbar.
     */
    public static final ModConfigSpec.BooleanValue SIGHT_EYE_SCROLL_SLOT;

    /**
     * Where the eye slot of the Sight sits on container screens. The hotbar anchors put it beside the hotbar and flip to the other side when it
     * would leave the screen. Custom puts it at {@link #EYE_SLOT_X} and {@link #EYE_SLOT_Y}.
     */
    public static final ModConfigSpec.EnumValue<EyeSlotPlacement.Anchor> EYE_SLOT_ANCHOR;

    /**
     * Custom eye slot position, from the left edge of the container screen. Only used with the custom anchor.
     */
    public static final ModConfigSpec.IntValue EYE_SLOT_X;

    /**
     * Custom eye slot position, from the top edge of the container screen. Only used with the custom anchor.
     */
    public static final ModConfigSpec.IntValue EYE_SLOT_Y;

    /**
     * How far around the player the Sight scans for suspicious blocks to glint through cover. Zero turns the glint off.
     */
    public static final ModConfigSpec.IntValue SIGHT_GLINT_RADIUS;

    /**
     * Blocks the glint scan checks each tick. Higher finds glints sooner, and costs more in each tick.
     */
    public static final ModConfigSpec.IntValue SIGHT_GLINT_BUDGET;

    /**
     * Screen corner or edge where the Casting Stylus HUD is anchored.
     */
    public static final ModConfigSpec.EnumValue<StylusHudAnchor> STYLUS_HUD_ANCHOR;

    /**
     * Horizontal offset of the Casting Stylus HUD in GUI pixels from the anchored edge or center.
     */
    public static final ModConfigSpec.IntValue STYLUS_HUD_X;

    /**
     * Vertical offset of the Casting Stylus HUD in GUI pixels from the anchored edge or center.
     */
    public static final ModConfigSpec.IntValue STYLUS_HUD_Y;

    /**
     * Shows the action hints panel while a Casting Stylus is held.
     */
    public static final ModConfigSpec.BooleanValue STYLUS_ACTION_HINTS;

    /**
     * Merges the Casting Stylus action hints into the main Casting Stylus HUD, below the selected lens.
     */
    public static final ModConfigSpec.BooleanValue STYLUS_ACTION_HINTS_MERGED;

    /**
     * Screen corner or edge where the separate Casting Stylus action hints panel is anchored.
     */
    public static final ModConfigSpec.EnumValue<StylusHudAnchor> STYLUS_ACTION_HINTS_ANCHOR;

    /**
     * Horizontal offset of the separate Casting Stylus action hints panel in GUI pixels from the anchored edge or center.
     */
    public static final ModConfigSpec.IntValue STYLUS_ACTION_HINTS_X;

    /**
     * Vertical offset of the separate Casting Stylus action hints panel in GUI pixels from the anchored edge or center.
     */
    public static final ModConfigSpec.IntValue STYLUS_ACTION_HINTS_Y;

    /**
     * Shows a brief ring of glints around the Seeking Scarab while its owner cannot see it, for example behind a wall. Only the owner sees it.
     */
    public static final ModConfigSpec.BooleanValue SCARAB_LINE_OF_SIGHT_HALO;

    /**
     * Shows translucent placement ghosts and the crosshair capacity preview while a water clock or astrolabe ring is held. Off, the blocks are
     * placed only against block faces like ordinary blocks.
     */
    public static final ModConfigSpec.BooleanValue ORRERY_PLACEMENT_GHOSTS;

    /**
     * Set once the Scribe's Desk tutorial has opened for the first time, so it opens automatically only once.
     */
    public static final ModConfigSpec.BooleanValue SCRIBES_DESK_TUTORIAL_SEEN;

    public static final ModConfigSpec SPEC;

    static {
        // interface
        BUILDER.comment("HUD overlays and item tooltip settings.")
                .translation("config.principiamagica.interface")
                .push("interface");

        // interface.block_info
        BUILDER.comment("Block information overlays for libation and golem workshop blocks.")
                .translation("config.principiamagica.interface.block_info")
                .push("block_info");
        BLOCK_HUD = BUILDER
                .comment("Show the information of a block under the crosshair in the HUD.")
                .translation("config.principiamagica.interface.block_info.hud")
                .define("hud", true);
        JADE_INFO = BUILDER
                .comment("Show the information of a block in the Jade tooltip, the same rows as the HUD.")
                .translation("config.principiamagica.interface.block_info.jade")
                .define("jade", false);
        BUILDER.pop();

        SHOW_PRINCIPLE_TOOLTIPS = BUILDER
                .comment("Whether item tooltips list the principles an item dissolves into. Always shows them, when Shift is held shows them only while Shift is held (with a hint line otherwise), and Never hides them entirely.")
                .translation("config.principiamagica.interface.showPrincipleTooltips")
                .defineEnum("showPrincipleTooltips", PrincipleTooltipMode.ALWAYS);
        BUILDER.pop();

        // eye_of_sight
        BUILDER.comment("Eye of Sight slot and glint scanning settings.")
                .translation("config.principiamagica.eye_of_sight")
                .push("eye_of_sight");

        // eye_of_sight.slot
        BUILDER.comment("Behavior and screen placement of the Sight eye slot.")
                .translation("config.principiamagica.eye_of_sight.slot")
                .push("slot");
        SIGHT_EYE_SCROLL_SLOT = BUILDER
                .comment("Scroll past the last hotbar slot to reach the eye slot of the Sight. Off, the eye is only reached with its key.")
                .translation("config.principiamagica.eye_of_sight.slot.scroll")
                .define("scroll", true);
        EYE_SLOT_ANCHOR = BUILDER
                .comment("Where the Sight eye slot sits on container screens: beside the hotbar on the right or the left, or at a custom position.")
                .translation("config.principiamagica.eye_of_sight.slot.anchor")
                .defineEnum("anchor", EyeSlotPlacement.Anchor.HOTBAR_RIGHT);
        EYE_SLOT_X = BUILDER
                .comment("Custom Sight eye slot position: pixels from the left edge of the container screen. Only used with the custom anchor.")
                .translation("config.principiamagica.eye_of_sight.slot.x")
                .defineInRange("x", -24, -1024, 1024);
        EYE_SLOT_Y = BUILDER
                .comment("Custom Sight eye slot position: pixels from the top edge of the container screen. Only used with the custom anchor.")
                .translation("config.principiamagica.eye_of_sight.slot.y")
                .defineInRange("y", 0, -1024, 1024);
        BUILDER.pop();

        // eye_of_sight.glint
        BUILDER.comment("Range and per-tick budget for the Sight's glint scan.")
                .translation("config.principiamagica.eye_of_sight.glint")
                .push("glint");
        SIGHT_GLINT_RADIUS = BUILDER
                .comment("Blocks around the player that the Sight scans for suspicious blocks to glint through cover. Zero turns the glint off.")
                .translation("config.principiamagica.eye_of_sight.glint.radius")
                .defineInRange("radius", 8, 0, 16);
        SIGHT_GLINT_BUDGET = BUILDER
                .comment("Blocks the Sight checks each tick when it scans for glints. A higher budget finds them sooner, and costs more each tick.")
                .translation("config.principiamagica.eye_of_sight.glint.budget")
                .defineInRange("budget", 256, 32, 4096);
        BUILDER.pop();

        BUILDER.pop();

        // stylus
        BUILDER.comment("Stylus HUD and hint settings.")
                .translation("config.principiamagica.stylus")
                .push("stylus");

        // stylus.casting_stylus
        BUILDER.comment("Casting Stylus HUD and usage hint settings.")
                .translation("config.principiamagica.stylus.casting_stylus")
                .push("casting_stylus");

        // stylus.casting_stylus.hud
        BUILDER.comment("Position of the main Casting Stylus HUD.")
                .translation("config.principiamagica.stylus.casting_stylus.hud")
                .push("hud");
        STYLUS_HUD_ANCHOR = BUILDER
                .comment("Screen corner or edge where the Casting Stylus HUD is anchored.")
                .translation("config.principiamagica.stylus.casting_stylus.hud.anchor")
                .defineEnum("anchor", StylusHudAnchor.BOTTOM_RIGHT);
        STYLUS_HUD_X = BUILDER
                .comment("Horizontal offset of the Casting Stylus HUD in GUI pixels. Positive values move right; negative values move left.")
                .translation("config.principiamagica.stylus.casting_stylus.hud.x")
                .defineInRange("x", 0, -1024, 1024);
        STYLUS_HUD_Y = BUILDER
                .comment("Vertical offset of the Casting Stylus HUD in GUI pixels. Positive values move down; negative values move up.")
                .translation("config.principiamagica.stylus.casting_stylus.hud.y")
                .defineInRange("y", 0, -1024, 1024);
        BUILDER.pop();

        // stylus.casting_stylus.usage_hints
        BUILDER.comment("Visibility, layout, and position of the Casting Stylus usage hints.")
                .translation("config.principiamagica.stylus.casting_stylus.usage_hints")
                .push("usage_hints");
        STYLUS_ACTION_HINTS = BUILDER
                .comment("Show the action hints panel while holding a Casting Stylus.")
                .translation("config.principiamagica.stylus.casting_stylus.usage_hints.enabled")
                .define("enabled", true);
        STYLUS_ACTION_HINTS_MERGED = BUILDER
                .comment("Show the Casting Stylus action hints inside the main Casting Stylus HUD, below the selected lens, using the main HUD's anchor and offsets. When enabled, anchor, x and y in this section are ignored.")
                .translation("config.principiamagica.stylus.casting_stylus.usage_hints.merged")
                .define("merged", false);
        STYLUS_ACTION_HINTS_ANCHOR = BUILDER
                .comment("Screen corner or edge where the separate Casting Stylus action hints panel is anchored. Ignored when merged is enabled.")
                .translation("config.principiamagica.stylus.casting_stylus.usage_hints.anchor")
                .defineEnum("anchor", StylusHudAnchor.BOTTOM_LEFT);
        STYLUS_ACTION_HINTS_X = BUILDER
                .comment("Horizontal offset of the separate Casting Stylus action hints panel in GUI pixels. Positive values move right; negative values move left. Ignored when merged is enabled.")
                .translation("config.principiamagica.stylus.casting_stylus.usage_hints.x")
                .defineInRange("x", 0, -1024, 1024);
        STYLUS_ACTION_HINTS_Y = BUILDER
                .comment("Vertical offset of the separate Casting Stylus action hints panel in GUI pixels. Positive values move down; negative values move up. Ignored when merged is enabled.")
                .translation("config.principiamagica.stylus.casting_stylus.usage_hints.y")
                .defineInRange("y", -16, -1024, 1024);
        BUILDER.pop();

        BUILDER.pop();
        BUILDER.pop();

        // world_display
        BUILDER.comment("In-world visual cues and placement previews.")
                .translation("config.principiamagica.world_display")
                .push("world_display");
        SCARAB_LINE_OF_SIGHT_HALO = BUILDER
                .comment("Show a brief ring of glints around the Seeking Scarab while you cannot see it, for example behind a wall. Only its owner sees it.")
                .translation("config.principiamagica.world_display.scarabLineOfSightHalo")
                .define("scarabLineOfSightHalo", true);
        ORRERY_PLACEMENT_GHOSTS = BUILDER
                .comment("Show translucent placement ghosts and capacity preview lines while holding a water clock or astrolabe ring.")
                .translation("config.principiamagica.world_display.orreryPlacementGhosts")
                .define("orreryPlacementGhosts", true);
        BUILDER.pop();

        // other
        BUILDER.comment("Miscellaneous client state and preferences.")
                .translation("config.principiamagica.other")
                .push("other");
        SCRIBES_DESK_TUTORIAL_SEEN = BUILDER
                .comment("Set once the Scribe's Desk tutorial has been shown. It opens automatically the first time a desk is opened.")
                .translation("config.principiamagica.other.scribesDeskTutorialSeen")
                .define("scribesDeskTutorialSeen", false);
        BUILDER.pop();

        SPEC = BUILDER.build();
    }

    private ClientConfig() {
    }

    /**
     * Screen corner or edge anchor for the Casting Stylus HUD.
     */
    public enum StylusHudAnchor implements TranslatableEnum {
        TOP_LEFT(CastingStylusHudLayout.Anchor.TOP_LEFT),
        TOP_CENTER(CastingStylusHudLayout.Anchor.TOP_CENTER),
        TOP_RIGHT(CastingStylusHudLayout.Anchor.TOP_RIGHT),
        MIDDLE_LEFT(CastingStylusHudLayout.Anchor.MIDDLE_LEFT),
        MIDDLE_RIGHT(CastingStylusHudLayout.Anchor.MIDDLE_RIGHT),
        BOTTOM_LEFT(CastingStylusHudLayout.Anchor.BOTTOM_LEFT),
        BOTTOM_CENTER(CastingStylusHudLayout.Anchor.BOTTOM_CENTER),
        BOTTOM_RIGHT(CastingStylusHudLayout.Anchor.BOTTOM_RIGHT);

        private final CastingStylusHudLayout.Anchor layoutAnchor;

        StylusHudAnchor(CastingStylusHudLayout.Anchor layoutAnchor) {
            this.layoutAnchor = layoutAnchor;
        }

        public CastingStylusHudLayout.Anchor toLayoutAnchor() {
            return this.layoutAnchor;
        }

        @Override
        public Component getTranslatedName() {
            return Component.translatable("config.principiamagica.stylus_hud_anchor." + this.name().toLowerCase(Locale.ROOT));
        }
    }

    /**
     * When the generic offering line ("Principles: ...") of an item tooltip shows.
     */
    public enum PrincipleTooltipMode implements TranslatableEnum {
        ALWAYS,
        WHEN_SHIFT_HELD,
        NEVER;

        @Override
        public Component getTranslatedName() {
            return Component.translatable("config.principiamagica.show_principle_tooltips." + this.name().toLowerCase(Locale.ROOT));
        }
    }
}
