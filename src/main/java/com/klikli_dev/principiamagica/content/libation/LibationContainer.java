// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation;

import com.klikli_dev.principiamagica.content.chain.Chain;
import com.klikli_dev.principiamagica.content.chain.Libation;
import net.minecraft.core.Direction;
import org.jspecify.annotations.Nullable;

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
     * The tank that a face of the container exposes as its libation, for fills and pours through that face. Null if the face exposes
     * something else, e.g. the byproduct of a Natron Bed from below. Those go through the fluid capability instead.
     *
     * @param side the clicked face, or null.
     * @return the tank of the face, or null.
     */
    default @Nullable LibationTank tankFor(@Nullable Direction side) {
        return this.libationTank();
    }
}
