// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.orrery.client;

import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The render state of an astrolabe ring: the ring, its bead and the glow overlay, whether it counts for an orrery and the animation clock.
 */
public class AstrolabeRingRenderState extends BlockEntityRenderState {

    public BlockState baseState;
    public final BlockModelRenderState main = new BlockModelRenderState();
    public final BlockModelRenderState bead = new BlockModelRenderState();
    public float facingDegrees;
    public double animationSeconds;
    public float phase;
    public boolean counts;
}
