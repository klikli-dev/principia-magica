// SPDX-FileCopyrightText: 2026 klikli-dev
//
// SPDX-License-Identifier: MIT

package com.klikli_dev.principiamagica.content.golem.workshop.archive;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;

/**
 * A slate's memory of the wall it belongs to: the index position and the wall's shape. It lets a loaded slate find its wall without
 * loading the index's chunk and lets a removing block recover the old wall after its block entity is gone.
 */
public record ArchiveWallRef(BlockPos index, ArchiveWallShape shape) {

    public static final Codec<ArchiveWallRef> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            BlockPos.CODEC.fieldOf("index").forGetter(ArchiveWallRef::index),
            ArchiveWallShape.CODEC.fieldOf("shape").forGetter(ArchiveWallRef::shape)
    ).apply(instance, ArchiveWallRef::new));
}
