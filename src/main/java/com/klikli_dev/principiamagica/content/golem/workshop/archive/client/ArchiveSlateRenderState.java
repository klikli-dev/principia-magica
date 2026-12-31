// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive.client;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The render state of an archive slate: which slots are used, the inscription variant of each slot and how far each newly used slot has
 * faded in.
 */
public class ArchiveSlateRenderState extends BlockEntityRenderState {

    public BlockState baseState;
    public BlockPos blockPos;
    public BlockPos lastPos;
    public float facingDegrees;
    public int slotMask;
    public final int[] slotVariants = new int[9];
    public final float[] slotAlphas = new float[9];
    public int lastMask = -1;
    public final long[] slotFadeStart = new long[9];
}
