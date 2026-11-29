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
}
