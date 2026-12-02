// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.channel;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

/**
 * A block that a libation channel connects to sideways. The one place that decides what counts as a connectable neighbour is
 * {@link #connects}: a block implements this interface, and {@link #connectsSide} says for each side whether a channel there connects.
 */
public interface ChannelConnectable {

    /**
     * @param state         the state of the connectable block.
     * @param towardsChannel the horizontal direction from the block to the channel.
     * @return true if a channel opens its side towards the block. Connectable by default on every side.
     */
    default boolean connectsSide(BlockState state, Direction towardsChannel) {
        return true;
    }

    /**
     * @param state          the state of the neighbour.
     * @param towardsChannel the horizontal direction from the neighbour to the channel.
     * @return true if a channel opens its side towards a neighbour of this state, on that side.
     */
    static boolean connects(BlockState state, Direction towardsChannel) {
        return state.getBlock() instanceof ChannelConnectable connectable && connectable.connectsSide(state, towardsChannel);
    }
}
