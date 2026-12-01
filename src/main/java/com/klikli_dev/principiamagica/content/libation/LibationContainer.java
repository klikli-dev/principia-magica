// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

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
     * Whether the hand tools of the player, the clay phial and the natron sponge, act on this container. A container that only passes libation
     * on to the blocks below it, like the libation channel, returns false: the tools pass through it, and it is only fed by spouts and channels.
     *
     * @return true by default.
     */
    default boolean acceptsHandTools() {
        return true;
    }

    /**
     * Whether libation may be taken out of this container right now, by the fluid capability (pipes, sponges) or by a clay phial. Reads, such
     * as the HUD and the comparator, are not affected. A container that holds its libation back, like the Nemset Jar while it collects, returns false.
     *
     * @return true by default.
     */
    default boolean releasesLibation() {
        return true;
    }

}
