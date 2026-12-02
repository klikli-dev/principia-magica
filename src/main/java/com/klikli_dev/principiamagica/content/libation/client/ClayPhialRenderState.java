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
 *
 * @param principles the principles of the chain in chain order, empty if the phial is empty
 * @param shiftDown  whether the shift key is currently held
 */
public record ClayPhialRenderState(List<PrincipleMark> principles, boolean shiftDown) {

    /**
     * A principle of the chain, with what is needed to draw it: the texture of its icon and its colour.
     *
     * @param texture the icon texture, see {@link Principle#texture(Identifier)}
     * @param color   the colour of the principle, RGB (0xRRGGBB)
     */
    public record PrincipleMark(Identifier texture, int color) {
    }
}
