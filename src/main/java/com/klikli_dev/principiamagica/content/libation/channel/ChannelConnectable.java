// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.channel;

import net.minecraft.world.level.block.state.BlockState;

/**
 * A block that a libation channel connects to sideways. The one place that decides what counts as a connectable neighbour is
 * {@link #connects}: a block implements this interface to be connectable, and the channel opens its side towards it.
 */
public interface ChannelConnectable {

    /**
     * @return true if a libation channel opens its side towards a neighbour of this state.
     */
    static boolean connects(BlockState state) {
        return state.getBlock() instanceof ChannelConnectable;
    }
}
