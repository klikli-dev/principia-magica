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
    public float time;
}
