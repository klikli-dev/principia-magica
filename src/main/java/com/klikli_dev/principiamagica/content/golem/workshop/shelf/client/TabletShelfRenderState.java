// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.shelf.client;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.Direction;

import java.util.List;

/**
 * The render state of a tablet shelf: one render state per slot, in slot order, and the facing that turns the slots.
 */
public class TabletShelfRenderState extends BlockEntityRenderState {
    public List<ItemStackRenderState> items = List.of();
    public Direction facing = Direction.NORTH;
}
