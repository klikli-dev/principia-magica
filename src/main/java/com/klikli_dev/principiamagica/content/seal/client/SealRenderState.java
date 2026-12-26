// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.seal.client;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.Direction;

import java.util.List;

/**
 * The render state of a seal: its icons, and the facing that turns the model.
 */
public class SealRenderState extends BlockEntityRenderState {
    public List<ItemStackRenderState> items = List.of();
    public Direction facing = Direction.NORTH;
    /**
     * Whether the seal shows its more mark, which moves the icons of two down.
     */
    public boolean more;
}
