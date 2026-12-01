// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;

/**
 * A block entity that holds a single {@link Libation} in a {@link LibationTank}. Phials and sponges act on containers.
 */
public interface LibationContainer {

    /**
     * @return the libation held, {@link Libation#EMPTY} if none.
     */
    Libation getLibation();

    /**
     * @return the tank that holds the libation. Fills and pours go through it, so they follow the identical-chain rule and the limits.
     */
    LibationTank libationTank();

    /**
     * The tank that takes a libation of the chain that flows into this container from a spout, tap, phial or top-up. Usually the
     * main tank. A container that routes some chains elsewhere (the Libation Slab's Bitumen charge) overrides it. The tank may still
     * refuse the libation, see {@link LibationTank#accepting}.
     *
     * @param chain the chain that flows in.
     * @return the tank that takes it.
     */
    default LibationTank intake(Chain chain) {
        return this.libationTank();
    }

    /**
     * Whether the hand tools of the player, the clay phial and the natron sponge, act on this container. A container that only passes libation
     * on to the blocks below it, like the libation channel, returns false: the tools pass through it, and it is only fed by spouts and channels.
     *
     * @return true by default.
     */
    default boolean acceptsHandTools() {
        return true;
    }

}
