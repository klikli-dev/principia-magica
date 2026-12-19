// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.kernel;

import net.minecraft.world.item.Item;

/**
 * The kernel of one metal, see {@link OreKernels}. The metal tells the datagen and the renderer which colours and ingot the kernel has.
 */
public class OreKernelItem extends Item {

    private final OreKernels.Metal metal;

    public OreKernelItem(Properties properties, OreKernels.Metal metal) {
        super(properties);
        this.metal = metal;
    }

    /**
     * @return the metal of the kernel.
     */
    public OreKernels.Metal metal() {
        return this.metal;
    }
}
