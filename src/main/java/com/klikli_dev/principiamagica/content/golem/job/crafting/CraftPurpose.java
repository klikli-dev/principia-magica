// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.job.crafting;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.StreamCodec;
import com.mojang.datafixers.util.Either;

/**
 * What the crafted items of a run are for. Only the stock target exists: a container whose Clay Seal keeps the item in stock. Orders
 * (PRINCIPIA-73) add another variant here, and the rest of the run works the same way.
 * <p>
 * Saved as a map with the container, the form of the PRINCIPIA-4 runs was the bare position. Both load, only the map is written.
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

    /**
     * The map form of a purpose, written as {@code {container: [x, y, z]}}.
     */
    Codec<Stock> STOCK_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("container").forGetter(Stock::container)
    ).apply(instance, Stock::new));

    /**
     * Writes the map form. Reads the map form, or the bare position of a PRINCIPIA-4 run.
     */
    Codec<CraftPurpose> CODEC = Codec.either(STOCK_CODEC, BlockPos.CODEC).xmap(
            either -> either.<CraftPurpose>map(stock -> stock, Stock::new),
            purpose -> Either.left(new Stock(purpose.container())));

    StreamCodec<ByteBuf, CraftPurpose> STREAM_CODEC = BlockPos.STREAM_CODEC.<CraftPurpose>map(Stock::new, CraftPurpose::container);
}
