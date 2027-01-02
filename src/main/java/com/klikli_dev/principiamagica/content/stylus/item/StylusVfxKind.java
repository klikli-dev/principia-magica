// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.stylus.item;

/**
 * World-space Casting Stylus effects sent to nearby clients and drawn by the stylus pulse renderer.
 */
public enum StylusVfxKind {
    /**
     * A short expanding ribbon ring around a point, used for radial casts, pulses and area effects.
     */
    RING,
    /**
     * A temporary mark of the Seal of Ma'at around a point or block.
     */
    SEAL_MARK,
    /**
     * A brief slicing flash where a Lunar Crescent strikes, drawn as crossed glowing slash arcs.
     */
    SLICE
}
