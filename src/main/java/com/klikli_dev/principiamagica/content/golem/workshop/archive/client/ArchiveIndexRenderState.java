// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive.client;

import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The render state of an archive index: its dial model and the facing and rotation to draw it with.
 */
public class ArchiveIndexRenderState extends BlockEntityRenderState {

    public BlockState baseState;
    public final BlockModelRenderState dial = new BlockModelRenderState();
    public float facingDegrees;
    public float dialAngleDegrees;
}
