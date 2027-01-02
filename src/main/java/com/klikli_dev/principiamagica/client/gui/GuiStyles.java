// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.client.gui;

import com.klikli_dev.codedefinedgui.api.style.BuiltinGuiParts;
import com.klikli_dev.codedefinedgui.api.style.GuiPartKey;
import com.klikli_dev.codedefinedgui.api.style.GuiStyle;
import com.klikli_dev.codedefinedgui.api.style.GuiStyleContext;
import com.klikli_dev.codedefinedgui.api.style.GuiStyleKey;
import com.klikli_dev.codedefinedgui.api.style.GuiStyleProperties;
import com.klikli_dev.codedefinedgui.api.style.GuiStyleRegistry;
import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.codedefinedgui.api.widget.tab.TabIcon;
import com.klikli_dev.principiamagica.PrincipiaMagica;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The "clay tablet and faience" theme of the golem GUI, registered as {@link #GOLEM}.
 * <p>
 * The style maps two things: CodeDefinedGui's player inventory parts and the shared widget parts ({@link BuiltinGuiParts}), so the
 * generic widgets of CodeDefinedGui look like this theme. Screen decorations (panels, insets, icons) are looked up with {@link #part(String)}
 * and {@link #sprite(String)}, which share one table, so the default sprite and the style never drift apart.
 */
public final class GuiStyles {

    public static final GuiStyleKey GOLEM = GuiStyleKey.of(PrincipiaMagica.loc("golem"));

    public static final int TEXT_PRIMARY = 0xFF3B0F13;
    public static final int TEXT_SECONDARY = 0xFF7A4A32;
    public static final int TEXT_ON_DARK = 0xFFF6E2B8;
    public static final int TEXT_DISABLED = 0xFF9C7F69;
    public static final int ROW_HIGHLIGHT = 0x33F1C995;
    /**
     * List colours on the dark {@code inset} background, shared by the golem's container list and the order board.
     */
    public static final int HEADING_COLOR = 0xFFEBAC26;
    public static final int LIST_COLOR = 0xFFF6E2B8;
    public static final int EXPLANATION_COLOR = 0xFFB0A89A;
    public static final int HINT_COLOR = 0xFF3FA59A;
    public static final int MISSING_COLOR = 0xFFFF5555;
    /**
     * Interior colour of the recessed terracotta {@code inset} sprite, and readable secondary/problem text colours on it
     * (at least 3.5:1 WCAG contrast). Kept separate from {@link #EXPLANATION_COLOR} and {@link #MISSING_COLOR}, which stay light for dark tooltips.
     */
    public static final int INSET_COLOR = 0xFFC58660;
    public static final int INSET_SECONDARY = 0xFF4A2511;
    public static final int INSET_PROBLEM = 0xFF6E0E12;
    /**
     * The gold of the selected button's frame, for a selected cell's frame.
     */
    public static final int GOLD = 0xFFFACD45;

    /**
     * Sprite name to the sprite's size. The sprite id is {@code principiamagica:golem/<name>}.
     */
    private static final Map<String, GuiSprite> SPRITES = new LinkedHashMap<>();

    static {
        sprite("panel", 48, 48);
        sprite("inventory_panel", 48, 48);
        sprite("inset", 16, 16);
        sprite("cartouche", 24, 16);
        sprite("portrait_frame", 58, 80);
        sprite("slot", 18, 18);
        sprite("slot_axiom", 26, 26);
        sprite("ghost_axiom", 16, 16);
        sprite("ghost_hand", 16, 16);
        sprite("tab", 32, 28);
        sprite("tab_hover", 32, 28);
        sprite("tab_selected", 32, 28);
        sprite("icon_golem", 16, 16);
        sprite("icon_auto_slip", 16, 16);
        sprite("button", 24, 24);
        sprite("button_hover", 24, 24);
        sprite("button_selected", 24, 24);
        sprite("button_disabled", 24, 24);
        sprite("mode_work", 32, 32);
        sprite("mode_follow", 32, 32);
        sprite("mode_stay", 32, 32);
        sprite("toggle_off", 26, 12);
        sprite("toggle_off_hover", 26, 12);
        sprite("toggle_on", 26, 12);
        sprite("toggle_on_hover", 26, 12);
        sprite("status_ok", 16, 16);
        sprite("status_idle", 16, 16);
        sprite("status_warning", 16, 16);
        sprite("status_problem", 16, 16);
        sprite("bar_background", 58, 7);
        sprite("bar_fill", 56, 5);
        sprite("scrollbar_track", 6, 16);
        sprite("scrollbar_handle", 6, 12);
        sprite("scrollbar_handle_hover", 6, 12);
        sprite("icon_zone", 16, 16);
        sprite("icon_deposit", 16, 16);
        sprite("icon_supply", 16, 16);
        sprite("icon_intake", 16, 16);
        sprite("icon_sorted", 16, 16);
        sprite("icon_catch_all", 16, 16);
        sprite("icon_unlink", 16, 16);
        sprite("icon_leave_shared", 16, 16);
        sprite("icon_contents", 16, 16);
        sprite("icon_craft", 16, 16);
        sprite("icon_orders", 16, 16);
        sprite("icon_standing", 16, 16);
        sprite("icon_settings", 16, 16);
        sprite("icon_cancel", 16, 16);
        sprite("icon_move_top", 16, 16);
        sprite("icon_favourite", 16, 16);
        sprite("icon_favourite_off", 16, 16);
        sprite("icon_back", 16, 16);
        sprite("icon_delivery", 16, 16);
        sprite("icon_pick", 16, 16);
        sprite("icon_to_player", 16, 16);
        sprite("switch_left", 26, 12);
        sprite("switch_left_hover", 26, 12);
        sprite("switch_right", 26, 12);
        sprite("switch_right_hover", 26, 12);
        sprite("divider", 32, 3);
    }

    private GuiStyles() {
    }

    private static void sprite(String name, int width, int height) {
        SPRITES.put(name, new GuiSprite(PrincipiaMagica.loc("golem/" + name), width, height));
    }

    /**
     * The horizontal shift of a tab's icon from the library's position, which is 6 pixels into the tab. The tab art is 32 pixels wide, so its
     * centre is at 16 in both states: the selected tab spans 0 to 32, and the unselected one spans 4 to 28, where the panel clips it. The library
     * draws the 16 pixel icon at 6, centre 14, two pixels left of the tab's centre. The shift of 2 puts the icon at 8 to 24, centre 16, in both
     * states. The item icon and the sprite icons all fill their 16 pixel box, so the same shift centres each of them.
     */
    public static final int TAB_ICON_SHIFT = 2;

    /**
     * @return a tab icon of the sprite, drawn at the mod's tab position, see {@link #TAB_ICON_SHIFT}
     */
    public static TabIcon tabIcon(GuiSprite sprite) {
        return tabIcon(TabIcon.sprite(sprite));
    }

    /**
     * @return a tab icon of any kind, such as an item, drawn at the mod's tab position, see {@link #TAB_ICON_SHIFT}. Every tab rail of the mod
     * passes its icons through here, so they all centre alike.
     */
    public static TabIcon tabIcon(TabIcon icon) {
        return (graphics, x, y) -> icon.extract(graphics, x + TAB_ICON_SHIFT, y);
    }

    /**
     * @return the default sprite of a golem GUI sprite, as in the texture folder. Used as fallback and to size the sprite
     */
    public static GuiSprite sprite(String name) {
        GuiSprite sprite = SPRITES.get(name);
        if (sprite == null) {
            throw new IllegalArgumentException("Unknown golem gui sprite: " + name);
        }
        return sprite;
    }

    /**
     * @return the part key of a decoration of the golem GUI, mapped to its sprite by the style
     */
    public static GuiPartKey part(String name) {
        return GuiPartKey.of(PrincipiaMagica.loc("gui/golem/" + name));
    }

    /**
     * Registers the golem style. Call once, during client setup, before any screen is opened.
     */
    public static void register() {
        GuiStyleRegistry.register(GOLEM, build());
    }

    /**
     * @return the style of the golem GUI, passed to the shared widgets of the golem screen
     */
    public static StyleContext context() {
        return new GuiStyleContext(GuiStyleRegistry.get(GOLEM));
    }

    private static GuiStyle build() {
        GuiStyle.Builder builder = GuiStyle.builder()
                .set(BuiltinGuiParts.PLAYER_INVENTORY_BACKGROUND, GuiStyleProperties.SPRITE, sprite("inventory_panel"))
                .set(BuiltinGuiParts.PLAYER_SLOT, GuiStyleProperties.SPRITE, sprite("slot"));

        for (Map.Entry<String, GuiSprite> entry : SPRITES.entrySet()) {
            builder.set(part(entry.getKey()), GuiStyleProperties.SPRITE, entry.getValue());
        }

        return builder
                .set(BuiltinGuiParts.TAB, GuiStyleProperties.SPRITE, sprite("tab"))
                .set(BuiltinGuiParts.TAB, GuiStyleProperties.HOVER_SPRITE, sprite("tab_hover"))
                .set(BuiltinGuiParts.TAB, GuiStyleProperties.ON_SPRITE, sprite("tab_selected"))
                .set(BuiltinGuiParts.ICON_TOGGLE_BUTTON, GuiStyleProperties.SPRITE, sprite("button"))
                .set(BuiltinGuiParts.ICON_TOGGLE_BUTTON, GuiStyleProperties.HOVER_SPRITE, sprite("button_hover"))
                .set(BuiltinGuiParts.ICON_TOGGLE_BUTTON, GuiStyleProperties.ON_SPRITE, sprite("button_selected"))
                .set(BuiltinGuiParts.ICON_TOGGLE_BUTTON, GuiStyleProperties.DISABLED_SPRITE, sprite("button_disabled"))
                .set(BuiltinGuiParts.TOGGLE_SWITCH, GuiStyleProperties.ON_SPRITE, sprite("toggle_on"))
                .set(BuiltinGuiParts.TOGGLE_SWITCH, GuiStyleProperties.OFF_SPRITE, sprite("toggle_off"))
                .set(BuiltinGuiParts.TOGGLE_SWITCH_HOVER, GuiStyleProperties.ON_SPRITE, sprite("toggle_on_hover"))
                .set(BuiltinGuiParts.TOGGLE_SWITCH_HOVER, GuiStyleProperties.OFF_SPRITE, sprite("toggle_off_hover"))
                .set(BuiltinGuiParts.TEXT, GuiStyleProperties.TEXT_COLOR, TEXT_PRIMARY)
                .set(BuiltinGuiParts.LABEL, GuiStyleProperties.TEXT_COLOR, TEXT_PRIMARY)
                .set(BuiltinGuiParts.LIST_ROW, GuiStyleProperties.COLOR, ROW_HIGHLIGHT)
                .set(BuiltinGuiParts.LIST_ROW, GuiStyleProperties.TEXT_COLOR, TEXT_PRIMARY)
                .set(BuiltinGuiParts.LIST_SCROLLBAR, GuiStyleProperties.SPRITE, sprite("scrollbar_track"))
                .set(BuiltinGuiParts.LIST_SCROLLBAR, GuiStyleProperties.HANDLE_SPRITE, sprite("scrollbar_handle"))
                .set(BuiltinGuiParts.LIST_SCROLLBAR, GuiStyleProperties.HANDLE_HOVER_SPRITE, sprite("scrollbar_handle_hover"))
                .set(BuiltinGuiParts.PROGRESS_BAR, GuiStyleProperties.SPRITE, sprite("bar_background"))
                .set(BuiltinGuiParts.PROGRESS_BAR, GuiStyleProperties.FILL_SPRITE, sprite("bar_fill"))
                .build();
    }
}
