// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.research.desk.client;

import com.klikli_dev.codedefinedgui.api.style.StyleContext;
import com.klikli_dev.codedefinedgui.api.texture.GuiSprite;
import com.klikli_dev.principiamagica.PrincipiaMagica;
import com.klikli_dev.principiamagica.client.gui.GuiStyles;
import com.klikli_dev.principiamagica.content.research.seshta.Mark;

/**
 * The sprites of the Scribe's Desk, in {@code textures/gui/sprites/scribes_desk/}. The nine-slice and tiling of the bands is set by their
 * {@code .png.mcmeta} files. The button sprites are the golem GUI's, see {@link GuiStyles}.
 */
final class DeskSprites {

    static final GuiSprite TITLE_BAND = named("title_band", 128, 14);
    static final GuiSprite CARTOUCHE = named("cartouche", 22, 22);
    static final GuiSprite CARTOUCHE_GAP = named("cartouche_gap", 22, 22);
    static final GuiSprite CARTOUCHE_SELECTED = named("cartouche_selected", 22, 22);
    /**
     * The hint of a reading that fits the gap, drawn under the selected overlay so a gap that is both selected and hinted shows both.
     */
    static final GuiSprite CARTOUCHE_HINT = named("cartouche_hint", 22, 22);
    static final GuiSprite RULED_OUT = named("ruled_out", 16, 16);
    static final GuiSprite ACTION_SACRIFICE = named("action_sacrifice", 16, 16);
    static final GuiSprite ACTION_POUR = named("action_pour", 16, 16);
    static final GuiSprite ACTION_SEAL = named("action_seal", 16, 16);
    static final GuiSprite ACTION_IDLE = named("action_idle", 16, 16);
    static final GuiSprite SLOT_OFFERING = named("slot_offering", 16, 16);
    static final GuiSprite SEPARATOR_H = named("separator_h", 16, 3);
    static final GuiSprite SEPARATOR_V = named("separator_v", 3, 16);
    static final GuiSprite READINGS_ROW_FIT = named("readings_row_fit", 64, 18);
    /**
     * The row under the pointer, a darker {@link #READINGS_ROW_FIT}.
     */
    static final GuiSprite READINGS_ROW_HOVER = named("readings_row_hover", 64, 18);
    static final GuiSprite SOLVED_STAMP = named("solved_stamp", 32, 32);
    static final GuiSprite INFO_BUTTON = named("info_button", 12, 12);
    static final GuiSprite INFO_BUTTON_HOVER = named("info_button_hover", 12, 12);
    /**
     * The button of the open tutorial: the same button, closing the tutorial layer.
     */
    static final GuiSprite CLOSE_BUTTON = named("close_button", 12, 12);
    static final GuiSprite CLOSE_BUTTON_HOVER = named("close_button_hover", 12, 12);
    /**
     * The papyrus's frame, 22x22, with the 18x18 slot frame at 2 pixels in. The ghost is drawn while the slot is empty, at the item position, the
     * same origin as an item in the slot.
     */
    static final GuiSprite SLOT_SESHTA = named("slot_seshta", 22, 22);
    static final GuiSprite SLOT_SESHTA_GHOST = named("slot_seshta_ghost", 16, 16);
    /**
     * The tutorial frame, a nine-slice with a border of 6, see its {@code .png.mcmeta}. It is stretched to the frame at any size.
     */
    static final GuiSprite TUTORIAL_FRAME = named("tutorial_frame", 64, 64);

    private static final GuiSprite MARK_EXACT = named("mark_exact", 9, 9);
    private static final GuiSprite MARK_TWIN = named("mark_twin", 9, 9);
    private static final GuiSprite MARK_KIN = named("mark_kin", 9, 9);
    private static final GuiSprite MARK_NONE = named("mark_none", 9, 9);

    private DeskSprites() {
    }

    /**
     * @return the glyph of the mark, 9x9.
     */
    static GuiSprite mark(Mark mark) {
        return switch (mark) {
            case EXACT -> MARK_EXACT;
            case TWIN -> MARK_TWIN;
            case KIN -> MARK_KIN;
            case NONE -> MARK_NONE;
        };
    }

    /**
     * @return the sprite of a golem GUI sprite as the style maps it, see {@link GuiStyles}. The button sprites of the desk are the golem's.
     */
    static GuiSprite fromStyle(StyleContext style, String name) {
        return style.sprite(GuiStyles.part(name), GuiStyles.sprite(name));
    }

    private static GuiSprite named(String name, int width, int height) {
        return new GuiSprite(PrincipiaMagica.loc("scribes_desk/" + name), width, height);
    }
}
