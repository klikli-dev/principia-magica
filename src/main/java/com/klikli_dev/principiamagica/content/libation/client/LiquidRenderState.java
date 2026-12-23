// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import com.klikli_dev.principiamagica.content.libation.LiquidArea;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;

public class LiquidRenderState extends BlockEntityRenderState {
    public LiquidArea liquid = LibationGeometry.TROUGH;
    public boolean visible;
    public float surfaceY;
    /**
     * The surface height in pixels, without the lift of {@link #surfaceY}. Items floating on the liquid follow this height.
     */
    public float surfaceLevel;
    public int color;
    public ItemStackRenderState item = new ItemStackRenderState();
    /**
     * True if the item is a block item. A block stands upright on the surface, instead of lying flat like an item.
     */
    public boolean blockItem;
    public float time;
}
