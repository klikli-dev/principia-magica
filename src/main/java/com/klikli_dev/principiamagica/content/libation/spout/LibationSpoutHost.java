// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.spout;

import net.minecraft.world.level.block.state.BlockState;

/**
 * A block entity that a libation spout can sit on: the Libation Slab, the Imbuing Trough and the Drying Slab. Each host drains through an
 * open spout, while its spout allows it, see {@link #mayDrain}.
 */
public interface LibationSpoutHost {

    /**
     * Ticks the drain of the host through its open spout, on the server. Called once per tick, after the host has updated what it holds.
     */
    void tickDrain();

    /**
     * @param spout the state of the spout on the host.
     * @return true if the spout may drain the host now. A host that drains freely always allows it, and a host that holds back its
     * libation for its item allows only what the item cannot use.
     */
    boolean mayDrain(BlockState spout);

    /**
     * @return the colour of the chain drained last, for the drip visuals.
     */
    int getDrainColor();
}
