// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.client;

import net.minecraft.core.Direction;

/**
 * The liquid of a libation channel, turned to the facing it flows to.
 */
public class ChannelRenderState extends LiquidRenderState {
    public Direction facing = Direction.NORTH;
}
