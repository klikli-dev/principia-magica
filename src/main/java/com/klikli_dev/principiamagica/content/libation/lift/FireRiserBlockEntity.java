// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.libation.lift;

import com.klikli_dev.principiamagica.registry.BlockEntityTypeRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The block entity of a {@link FireRiserBlock}. It holds no state: it exists so that the client can draw the liquid of the outlets, in the
 * riser renderer of the client package.
 */
public class FireRiserBlockEntity extends BlockEntity {

    public FireRiserBlockEntity(BlockPos pos, BlockState state) {
        super(BlockEntityTypeRegistry.FIRE_RISER.get(), pos, state);
    }
}
