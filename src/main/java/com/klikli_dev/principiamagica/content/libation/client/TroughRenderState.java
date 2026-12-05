// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;

import java.util.ArrayList;
import java.util.List;

/**
 * The liquid of the troughs beside a block: one liquid per trough section, see {@link TroughRendering}.
 */
public class TroughRenderState extends BlockEntityRenderState {
    public final List<LiquidRenderState> troughs = new ArrayList<>();
}
