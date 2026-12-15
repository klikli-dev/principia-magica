// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The streams of seeped water a seep jar feeds this frame: for each receiver that took water in the last cycle, the
 * camera-facing ribbon of its arc, in jar-local coordinates. Built afresh by {@link SeepJarRenderer} per frame.
 */
public class SeepJarRenderState extends BlockEntityRenderState {

    /**
     * One stream ribbon: the left and right edge of the arc at every sample point, equally long.
     */
    public record Stream(List<Vec3> left, List<Vec3> right) {
    }

    public final List<Stream> streams = new ArrayList<>();
    /**
     * The colour of the water, with alpha, in vanilla water tint like the slab's water.
     */
    public int color;
    /**
     * How far the texture has scrolled along the streams, in texture repeats, so the water visibly flows.
     */
    public float flowOffset;
}
