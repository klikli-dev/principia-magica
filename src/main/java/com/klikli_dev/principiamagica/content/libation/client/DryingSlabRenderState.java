// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

/**
 * The render state of the drying slab: the items on the reed mat, and the film of the libation in its tank under them.
 */
public class DryingSlabRenderState extends FlatItemsRenderState {

    public final LiquidRenderState film = new LiquidRenderState();
}
