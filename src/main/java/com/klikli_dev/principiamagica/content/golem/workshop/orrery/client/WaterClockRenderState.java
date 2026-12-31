// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery.client;

import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The render state of a water clock: the moving water surface, float with pointer, gear and the glow overlay, with tracking and progress.
 */
public class WaterClockRenderState extends BlockEntityRenderState {

    public BlockState baseState;
    public final BlockModelRenderState water = new BlockModelRenderState();
    public final BlockModelRenderState floatPointer = new BlockModelRenderState();
    public final BlockModelRenderState gear = new BlockModelRenderState();
    public float facingDegrees;
    public float progress;
    public boolean tracking;
}
