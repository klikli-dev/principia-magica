// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.principle.Principle;
import net.minecraft.resources.Identifier;

import java.util.List;

/**
 * Immutable render state of a clay phial. It only holds data that is not owned by the level, so that changes such as
 * the shift key trigger a re-render.
 * <p>
 * The state is also the model identity of the item in the GUI atlas, see {@code SpecialModelWrapper}. So the ticker fields,
 * which change over time, make the GUI redraw the icon exactly when the ticker moves, and hold the atlas copy otherwise.
 *
 * @param principles  the principles of the chain in chain order, empty if the phial is empty
 * @param shiftDown   whether the shift key is currently held
 * @param tickerLink  for a chain of several links outside the shift grid: the link whose icon is current on the ticker. 0 otherwise.
 * @param tickerShift for a chain of several links outside the shift grid: how far the ticker has slid, in canvas pixels. 0 while it holds. 0 otherwise.
 */
public record ClayPhialRenderState(List<PrincipleMark> principles, boolean shiftDown, int tickerLink, int tickerShift) {

    /**
     * A principle of the chain, with what is needed to draw it: the texture of its icon and its colour.
     *
     * @param texture the icon texture, see {@link Principle#texture(Identifier)}
     * @param color   the colour of the principle, RGB (0xRRGGBB)
     */
    public record PrincipleMark(Identifier texture, int color) {
    }
}
