// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery.client;

import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The render state of a scribal orrery: the three moving standalone models, the base state for breaking overlays and the animation clock.
 */
public class ScribalOrreryRenderState extends BlockEntityRenderState {

    public BlockState baseState;
    public final BlockModelRenderState core = new BlockModelRenderState();
    public final BlockModelRenderState ringInner = new BlockModelRenderState();
    public final BlockModelRenderState ringOuter = new BlockModelRenderState();
    public float facingDegrees;
    public double animationSeconds;
    public float phase;
    public float coreAngleDegrees;
    public float innerRingAngleDegrees;
    public float outerRingAngleDegrees;
}
