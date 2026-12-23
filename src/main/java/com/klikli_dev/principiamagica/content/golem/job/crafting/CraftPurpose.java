// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;

/**
 * What the crafted items of a run are for. Only the stock target exists: a container whose Clay Seal keeps the item in stock. Orders
 * (PRINCIPIA-73) add another variant here, and the rest of the run works the same way.
 */
public sealed interface CraftPurpose permits CraftPurpose.Stock {

    /**
     * The container the items go to, as its canonical position, see {@link com.klikli_dev.principiamagica.content.golem.job.storage.StorageItems#canonical}.
     */
    BlockPos container();

    /**
     * Keep the item in stock in the container.
     *
     * @param container the canonical position of the container
     */
    record Stock(BlockPos container) implements CraftPurpose {
    }

    Codec<CraftPurpose> CODEC = BlockPos.CODEC.<CraftPurpose>xmap(Stock::new, CraftPurpose::container);

    StreamCodec<ByteBuf, CraftPurpose> STREAM_CODEC = BlockPos.STREAM_CODEC.<CraftPurpose>map(Stock::new, CraftPurpose::container);
}
