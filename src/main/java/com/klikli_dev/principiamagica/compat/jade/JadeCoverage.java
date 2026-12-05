// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.compat.jade;

import com.klikli_dev.principiamagica.ClientConfig;
import com.klikli_dev.principiamagica.content.libation.LibationContainer;
import com.klikli_dev.principiamagica.content.libation.lift.FireLiftBlockEntity;
import com.klikli_dev.principiamagica.content.libation.trough.ImbuingTroughBlockEntity;
import snownee.jade.api.Accessor;
import snownee.jade.api.BlockAccessor;

/**
 * Decides when Jade's generic rows are redundant, because our own information shows the same thing. Read on the client, from the
 * config, so the server-side data does not depend on it.
 */
public final class JadeCoverage {

    private JadeCoverage() {
    }

    /**
     * @return true if our information of the libation blocks is shown, by the block HUD or by the Jade tooltip.
     */
    public static boolean ownInfoShown() {
        return ClientConfig.BLOCK_HUD.get() || ClientConfig.JADE_INFO.get();
    }

    /**
     * @return true if Jade's generic fluid row of the accessed block is redundant: it is a libation container and our information shows it.
     */
    public static boolean coversFluid(Accessor<?> accessor) {
        return ownInfoShown() && accessor instanceof BlockAccessor block && block.getBlockEntity() instanceof LibationContainer;
    }

    /**
     * @return true if Jade's generic item rows of the accessed block are redundant: our information shows its items, which are the imbuing
     * trough and the fuel of the Fire Lift.
     */
    public static boolean coversItems(Accessor<?> accessor) {
        return ownInfoShown() && accessor instanceof BlockAccessor block
                && (block.getBlockEntity() instanceof ImbuingTroughBlockEntity || block.getBlockEntity() instanceof FireLiftBlockEntity);
    }
}
